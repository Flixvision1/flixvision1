package com.example.network

import android.util.LruCache
import com.example.model.ArchiveDocDto
import com.example.model.ArchiveFileDto
import com.example.model.ArchiveMetadataResponseDto
import com.example.model.ArchiveMovieItem
import com.example.model.MediaType
import com.example.model.PlayerLaunchArgs
import com.example.model.ResolvedStream
import com.example.model.ServerResolutionKind
import com.example.model.StreamResolutionState
import com.example.model.StreamServer
import com.example.model.StreamUnavailableReason
import com.example.model.VideoTrailer
import com.example.model.WatchProviderSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ln

/**
 * Idiomatic Kotlin stream resolver combining Internet Archive's public Advanced Search &
 * Metadata endpoints with TMDB official videos and watch-provider metadata.
 *
 * Guarantees:
 * - Every network call runs strictly on [Dispatchers.IO].
 * - Strict normalized title + release-year validation prevents false matches or remakes.
 * - Never substitutes an unrelated hardcoded demo clip when a title lacks a real stream.
 * - Uses only a tiny bounded in-memory [LruCache] (zero extra disk cache beyond the shared 3 MB HTTP cap).
 */
class StreamResolver(
    private val archiveApiProvider: () -> InternetArchiveApiService
) {
    private val archiveApi: InternetArchiveApiService
        get() = archiveApiProvider()

    private data class CachedEntry<T>(
        val value: T,
        val expiresAtMs: Long
    )

    private val searchCache = LruCache<String, CachedEntry<List<ArchiveDocDto>>>(24)
    private val metadataCache = LruCache<String, CachedEntry<ArchiveMetadataResponseDto>>(24)

    /**
     * Fetches a page of free public-domain feature films from Internet Archive
     * (`collection:feature_films AND mediatype:movies`), matching the `getFreeMovies()` flow.
     */
    suspend fun getFreeMovies(
        page: Int = 1,
        rows: Int = 10
    ): List<ArchiveMovieItem> = withContext(Dispatchers.IO) {
        val safePage = page.coerceAtLeast(1)
        val safeRows = rows.coerceIn(1, 50)
        val response = archiveApi.searchMovies(
            query = InternetArchiveConfig.DEFAULT_FREE_MOVIES_QUERY,
            rows = safeRows,
            page = safePage
        )
        response.response?.docs.orEmpty().mapNotNull { doc ->
            val id = doc.identifier?.trim().orEmpty()
            val title = doc.title?.trim().orEmpty()
            if (id.isEmpty() || title.isEmpty()) return@mapNotNull null
            ArchiveMovieItem(
                identifier = id,
                title = title,
                year = extractFourDigitYear(doc.year ?: doc.date).orEmpty(),
                thumbnailUrl = InternetArchiveConfig.thumbnailUrl(id),
                embedUrl = InternetArchiveConfig.embedUrl(id)
            )
        }
    }

    /**
     * Resolves a direct `.mp4` playback URL for a known Internet Archive [identifier] via
     * `GET /metadata/{identifier}`, matching the `getMovieStreamUrl(identifier)` flow.
     * Returns `null` if the item is dark/restricted or has no direct `.mp4` file.
     */
    suspend fun getMovieStreamUrl(
        identifier: String,
        preferLowBandwidth: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        val cleanId = identifier.trim()
        if (cleanId.isEmpty()) return@withContext null
        val metadata = fetchMetadataCached(cleanId, forceRefresh = false)
        if (metadata.isUnavailableOrRestricted()) return@withContext null
        val chosen = pickBestMp4File(
            files = metadata.files,
            targetTitles = listOf(metadata.metadata?.title.orEmpty()),
            mediaType = MediaType.MOVIE,
            seasonNumber = null,
            episodeNumber = null,
            episodeTitle = null,
            preferLowBandwidth = preferLowBandwidth
        ) ?: return@withContext null
        val fileName = chosen.name?.trim().orEmpty()
        if (fileName.isEmpty()) null else InternetArchiveConfig.directDownloadUrl(cleanId, fileName)
    }

    /**
     * Resolves a real, title-specific playback source for [args] using the selected [server].
     * Always enriches unavailable states with TMDB [trailer] and [watchProviders] fallbacks.
     */
    suspend fun resolveStream(
        args: PlayerLaunchArgs,
        server: StreamServer,
        trailer: VideoTrailer?,
        watchProviders: WatchProviderSummary?,
        forceRefresh: Boolean = false
    ): StreamResolutionState = withContext(Dispatchers.IO) {
        if (server.resolutionKind == ServerResolutionKind.TMDB_OFFICIAL_SOURCES) {
            return@withContext StreamResolutionState.Unavailable(
                reason = StreamUnavailableReason.OFFICIAL_SOURCES_ONLY,
                serverName = server.name,
                trailer = trailer,
                watchProviders = watchProviders
            )
        }

        val targetTitles = buildList {
            if (args.title.isNotBlank()) add(args.title.trim())
            if (args.originalTitle.isNotBlank() &&
                !args.originalTitle.trim().equals(args.title.trim(), ignoreCase = true)
            ) {
                add(args.originalTitle.trim())
            }
        }
        if (targetTitles.isEmpty()) {
            return@withContext StreamResolutionState.Unavailable(
                reason = StreamUnavailableReason.NO_ARCHIVE_MATCH,
                serverName = server.name,
                trailer = trailer,
                watchProviders = watchProviders
            )
        }

        val targetYear = extractFourDigitYear(args.releaseYear)?.toIntOrNull()
        val broadSearch = server.resolutionKind == ServerResolutionKind.ARCHIVE_MULTI_COLLECTION
        val preferLowBandwidth = server.resolutionKind == ServerResolutionKind.ARCHIVE_FEATURE_LITE

        try {
            val rawDocs = LinkedHashMap<String, ArchiveDocDto>()
            for (candidateTitle in targetTitles) {
                val query = buildSearchQuery(
                    title = candidateTitle,
                    mediaType = args.mediaType,
                    broadCollections = broadSearch,
                    year = targetYear
                )
                val docs = fetchSearchCached(query, rows = if (broadSearch) 16 else 12, forceRefresh = forceRefresh)
                docs.forEach { doc ->
                    val id = doc.identifier?.trim().orEmpty()
                    if (id.isNotEmpty() && id !in rawDocs) {
                        rawDocs[id] = doc
                    }
                }
            }

            // If a strict year-bounded query returned nothing on broad search, retry without year filter
            // and let scoreCandidate() verify the exact ±2 year tolerance locally.
            if (rawDocs.isEmpty() && targetYear != null) {
                val fallbackQuery = buildSearchQuery(
                    title = targetTitles.first(),
                    mediaType = args.mediaType,
                    broadCollections = broadSearch,
                    year = null
                )
                fetchSearchCached(fallbackQuery, rows = 12, forceRefresh = forceRefresh).forEach { doc ->
                    val id = doc.identifier?.trim().orEmpty()
                    if (id.isNotEmpty() && id !in rawDocs) {
                        rawDocs[id] = doc
                    }
                }
            }

            val scoredCandidates = rawDocs.values
                .mapNotNull { doc ->
                    val score = scoreCandidate(
                        doc = doc,
                        targetTitles = targetTitles,
                        targetYear = targetYear,
                        mediaType = args.mediaType,
                        seasonNumber = args.seasonNumber,
                        episodeNumber = args.episodeNumber,
                        episodeTitle = args.episodeTitle
                    )
                    if (score != null) ScoredDoc(doc, score) else null
                }
                .sortedByDescending { it.score }
                .take(MAX_METADATA_CANDIDATES)

            if (scoredCandidates.isEmpty()) {
                return@withContext StreamResolutionState.Unavailable(
                    reason = StreamUnavailableReason.NO_ARCHIVE_MATCH,
                    serverName = server.name,
                    trailer = trailer,
                    watchProviders = watchProviders
                )
            }

            // Resolve metadata for top verified candidates so we can either return the primary
            // stream (HD/Lite) or prefer an alternate verified mirror on Archive Mirror.
            val playableMatches = ArrayList<ResolvedStream>(2)
            var embedFallback: Pair<String, String>? = null
            var restrictedFallbackTitle: String? = null

            for (scored in scoredCandidates) {
                val id = scored.doc.identifier?.trim().orEmpty()
                if (id.isEmpty()) continue

                val metadata = runCatching { fetchMetadataCached(id, forceRefresh = forceRefresh) }
                    .onFailure { if (it is CancellationException) throw it }
                    .getOrNull() ?: continue

                val metaTitle = metadata.metadata?.title?.trim()
                    ?: scored.doc.title?.trim()
                    ?: args.title

                // Double-check metadata year when the search result lacked one
                val metaYear = extractFourDigitYear(
                    metadata.metadata?.year ?: metadata.metadata?.date ?: scored.doc.year ?: scored.doc.date
                )?.toIntOrNull()
                if (targetYear != null && metaYear != null && abs(targetYear - metaYear) > MAX_YEAR_DELTA) {
                    continue
                }
                if (targetYear != null && targetYear >= MODERN_UNDATED_CUTOFF_YEAR && metaYear == null) {
                    continue
                }

                if (metadata.isUnavailableOrRestricted()) {
                    if (restrictedFallbackTitle == null) restrictedFallbackTitle = metaTitle
                    continue
                }

                val bestFile = pickBestMp4File(
                    files = metadata.files,
                    targetTitles = targetTitles,
                    mediaType = args.mediaType,
                    seasonNumber = args.seasonNumber,
                    episodeNumber = args.episodeNumber,
                    episodeTitle = args.episodeTitle,
                    preferLowBandwidth = preferLowBandwidth
                )

                if (bestFile != null) {
                    val fileName = bestFile.name?.trim().orEmpty()
                    if (fileName.isNotEmpty()) {
                        val directUrl = InternetArchiveConfig.directDownloadUrl(id, fileName)
                        playableMatches.add(
                            ResolvedStream(
                                serverId = server.id,
                                streamUrl = directUrl,
                                sourceTitle = metaTitle,
                                fileName = fileName.substringAfterLast('/'),
                                qualityBadge = buildQualityBadge(bestFile, preferLowBandwidth),
                                archiveIdentifier = id,
                                archiveEmbedUrl = InternetArchiveConfig.embedUrl(id),
                                isHls = false,
                                trailer = trailer,
                                watchProviders = watchProviders
                            )
                        )
                        // HD & Lite only need the highest-scoring verified copy;
                        // Archive Mirror looks for up to 2 verified copies to offer a distinct mirror.
                        if (!broadSearch || playableMatches.size >= 2) break
                    }
                } else if (embedFallback == null) {
                    val hasAnyRestrictedMp4 = metadata.files.any {
                        it.name?.endsWith(".mp4", ignoreCase = true) == true && it.restricted
                    }
                    if (hasAnyRestrictedMp4) {
                        if (restrictedFallbackTitle == null) restrictedFallbackTitle = metaTitle
                    } else if (metadata.files.any { isPlayableWebArchiveDerivative(it.name) }) {
                        embedFallback = id to metaTitle
                    }
                }
            }

            if (playableMatches.isNotEmpty()) {
                val chosen = if (broadSearch && playableMatches.size > 1) {
                    playableMatches[1]
                } else {
                    playableMatches[0]
                }
                return@withContext StreamResolutionState.Ready(chosen)
            }

            if (embedFallback != null) {
                val (embedId, embedTitle) = embedFallback
                return@withContext StreamResolutionState.Unavailable(
                    reason = StreamUnavailableReason.NO_MP4_FILE_EMBED_AVAILABLE,
                    serverName = server.name,
                    matchedArchiveTitle = embedTitle,
                    archiveEmbedUrl = InternetArchiveConfig.embedUrl(embedId),
                    trailer = trailer,
                    watchProviders = watchProviders
                )
            }

            if (restrictedFallbackTitle != null) {
                return@withContext StreamResolutionState.Unavailable(
                    reason = StreamUnavailableReason.ACCESS_RESTRICTED,
                    serverName = server.name,
                    matchedArchiveTitle = restrictedFallbackTitle,
                    trailer = trailer,
                    watchProviders = watchProviders
                )
            }

            StreamResolutionState.Unavailable(
                reason = StreamUnavailableReason.NO_ARCHIVE_MATCH,
                serverName = server.name,
                trailer = trailer,
                watchProviders = watchProviders
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            StreamResolutionState.Unavailable(
                reason = StreamUnavailableReason.NETWORK_ERROR,
                serverName = server.name,
                detailMessage = t.localizedMessage,
                trailer = trailer,
                watchProviders = watchProviders
            )
        }
    }

    fun clearMemoryCache() {
        searchCache.evictAll()
        metadataCache.evictAll()
    }

    private suspend fun fetchSearchCached(
        query: String,
        rows: Int,
        forceRefresh: Boolean
    ): List<ArchiveDocDto> {
        val key = "$rows|$query"
        if (!forceRefresh) {
            searchCache.getValid(key)?.let { return it }
        }
        val docs = archiveApi.searchMovies(query = query, rows = rows, page = 1)
            .response?.docs.orEmpty()
        searchCache.put(key, CachedEntry(docs, System.currentTimeMillis() + CACHE_TTL_MS))
        return docs
    }

    private suspend fun fetchMetadataCached(
        identifier: String,
        forceRefresh: Boolean
    ): ArchiveMetadataResponseDto {
        if (!forceRefresh) {
            metadataCache.getValid(identifier)?.let { return it }
        }
        val meta = archiveApi.getItemMetadata(identifier)
        metadataCache.put(identifier, CachedEntry(meta, System.currentTimeMillis() + CACHE_TTL_MS))
        return meta
    }

    private fun <T> LruCache<String, CachedEntry<T>>.getValid(key: String): T? {
        val entry = get(key) ?: return null
        if (System.currentTimeMillis() > entry.expiresAtMs) {
            remove(key)
            return null
        }
        return entry.value
    }

    private fun buildSearchQuery(
        title: String,
        mediaType: MediaType,
        broadCollections: Boolean,
        year: Int?
    ): String {
        val sanitized = sanitizeLucenePhrase(title)
        val collectionClause = when {
            mediaType == MediaType.TV && !broadCollections ->
                "(collection:classic_tv OR collection:television OR collection:feature_films)"
            broadCollections ->
                "collection:(feature_films OR classic_films OR sci_fi_horror OR film_noir OR comedy_films OR silent_films OR animationandcartoons OR classic_tv OR television OR opensource_movies OR documentaryfilms)"
            else ->
                "collection:feature_films"
        }
        val base = "$collectionClause AND mediatype:movies AND title:(\"$sanitized\")"
        return if (year != null && mediaType == MediaType.MOVIE) {
            val from = (year - MAX_YEAR_DELTA).coerceAtLeast(1888)
            val to = year + MAX_YEAR_DELTA
            "$base AND year:[$from TO $to]"
        } else {
            base
        }
    }

    private fun scoreCandidate(
        doc: ArchiveDocDto,
        targetTitles: List<String>,
        targetYear: Int?,
        mediaType: MediaType,
        seasonNumber: Int?,
        episodeNumber: Int?,
        episodeTitle: String?
    ): Double? {
        val docId = doc.identifier?.trim().orEmpty()
        val rawDocTitle = doc.title?.trim().orEmpty()
        if (docId.isEmpty() || rawDocTitle.isEmpty()) return null

        val normalizedDoc = normalizeTitle(rawDocTitle)
        if (normalizedDoc.isEmpty()) return null
        val docTokens = tokenize(normalizedDoc)
        if (docTokens.isEmpty()) return null

        // Reject trailers, reviews, commentaries, soundtracks, etc. unless the target title contains them
        val targetAllLower = targetTitles.joinToString(" ").lowercase(Locale.US)
        val rawDocLower = rawDocTitle.lowercase(Locale.US)
        if (NOISE_KEYWORDS.any { keyword ->
                containsWholePhrase(rawDocLower, keyword) && !containsWholePhrase(targetAllLower, keyword)
            }
        ) {
            return null
        }

        // Strict year check to prevent matching different-decade remakes or homonyms
        val docYear = extractFourDigitYear(doc.year ?: doc.date ?: rawDocTitle)?.toIntOrNull()
        var yearBonus = 0.0
        if (targetYear != null) {
            if (docYear != null) {
                val delta = abs(targetYear - docYear)
                if (delta > MAX_YEAR_DELTA) return null
                yearBonus = when (delta) {
                    0 -> 40.0
                    1 -> 24.0
                    else -> 10.0
                }
            } else if (targetYear >= MODERN_UNDATED_CUTOFF_YEAR) {
                // Modern theatrical titles rarely reside in undated public-domain uploads
                return null
            }
        }

        var bestTitleScore: Double? = null
        val docNoTrailingYear = stripTrailingYear(normalizedDoc)
        val docNoArticle = stripLeadingArticle(docNoTrailingYear)

        for (target in targetTitles) {
            val normTarget = stripTrailingYear(normalizeTitle(target))
            if (normTarget.isEmpty()) continue
            val targetNoArticle = stripLeadingArticle(normTarget)
            val targetTokens = tokenize(targetNoArticle)
            val candidateDocTokens = tokenize(docNoArticle)
            if (targetTokens.isEmpty() || candidateDocTokens.isEmpty()) continue

            val score = when {
                docNoTrailingYear == normTarget || docNoArticle == targetNoArticle -> 100.0
                docNoArticle.startsWith("$targetNoArticle ") &&
                    isBenignSuffix(docNoArticle.removePrefix(targetNoArticle).trim()) -> 90.0
                // Single-word titles (e.g. "Dune", "Heat", "Up") must match strictly + have matching year if known
                targetTokens.size == 1 -> null
                else -> {
                    val coreTarget = targetTokens.filterNot { it in STOP_WORDS }.ifEmpty { targetTokens }
                    val coreDoc = candidateDocTokens.filterNot { it in STOP_WORDS }.ifEmpty { candidateDocTokens }
                    val docWithoutBenign = coreDoc.filterNot { it in BENIGN_SUFFIX_TOKENS || it.isFourDigitYear() }
                        .ifEmpty { coreDoc }
                    val allTargetPresent = coreTarget.all { it in docWithoutBenign }
                    if (!allTargetPresent) {
                        null
                    } else {
                        val overlap = coreTarget.count { it in docWithoutBenign }.toDouble()
                        val f1 = (2.0 * overlap) / (coreTarget.size + docWithoutBenign.size).toDouble()
                        if (f1 >= 0.85) 75.0 * f1 else null
                    }
                }
            }

            if (score != null && (bestTitleScore == null || score > bestTitleScore)) {
                bestTitleScore = score
            }
        }

        // Single-word movie titles also require an explicit matching year when TMDB provides one
        val allSingleWord = targetTitles.all { tokenize(stripLeadingArticle(normalizeTitle(it))).size <= 1 }
        if (allSingleWord && targetYear != null && docYear == null) {
            return null
        }

        val titleScore = bestTitleScore ?: return null

        // For TV episodes, check episode code or episode title bonus and avoid wrong-episode matches
        var episodeBonus = 0.0
        if (mediaType == MediaType.TV && seasonNumber != null && episodeNumber != null) {
            val foundCode = EPISODE_CODE_REGEX.find(rawDocLower)
            if (foundCode != null) {
                val foundS = foundCode.groupValues[1].toIntOrNull()
                val foundE = foundCode.groupValues[2].toIntOrNull()
                if (foundS != null && foundE != null) {
                    if (foundS != seasonNumber || foundE != episodeNumber) return null
                    episodeBonus += 35.0
                }
            }
            val cleanEpTitle = episodeTitle?.let(::normalizeTitle).orEmpty()
            if (cleanEpTitle.length >= 4 && normalizedDoc.contains(cleanEpTitle)) {
                episodeBonus += 25.0
            }
        }

        val downloads = doc.downloads?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
        val popularityBonus = ln(downloads.toDouble() + 1.0) * 1.5
        return titleScore + yearBonus + episodeBonus + popularityBonus
    }

    private fun pickBestMp4File(
        files: List<ArchiveFileDto>,
        targetTitles: List<String>,
        mediaType: MediaType,
        seasonNumber: Int?,
        episodeNumber: Int?,
        episodeTitle: String?,
        preferLowBandwidth: Boolean
    ): ArchiveFileDto? {
        val targetLower = targetTitles.joinToString(" ").lowercase(Locale.US)
        val mp4Candidates = files.filter { file ->
            val name = file.name?.trim().orEmpty()
            if (name.isEmpty() || !name.endsWith(".mp4", ignoreCase = true)) return@filter false
            if (file.restricted) return@filter false
            val baseName = name.substringAfterLast('/').lowercase(Locale.US)
            if (FILE_NOISE_KEYWORDS.any { kw ->
                    baseName.contains(kw) && !targetLower.contains(kw)
                }
            ) {
                return@filter false
            }
            true
        }
        if (mp4Candidates.isEmpty()) return null

        // Filter out corrupt/tiny stub MP4s (< 512 KB) whenever a real video file exists
        val sized = mp4Candidates.filter { it.sizeBytes == 0L || it.sizeBytes >= MIN_VALID_MP4_BYTES }
            .ifEmpty { return null }

        // For movies, filter out short clips (< 3 min) when length metadata is available
        val durationFiltered = if (mediaType == MediaType.MOVIE) {
            val fullLength = sized.filter { it.lengthSeconds == 0.0 || it.lengthSeconds >= MIN_MOVIE_DURATION_SEC }
            if (fullLength.isNotEmpty()) fullLength
            else if (sized.all { it.lengthSeconds in 1.0..MIN_MOVIE_DURATION_SEC }) return null
            else sized
        } else {
            sized
        }

        // For TV packs containing multiple episodes in one Archive item, target the requested episode
        val episodeMatched = if (mediaType == MediaType.TV && seasonNumber != null && episodeNumber != null) {
            val exactEp = durationFiltered.filter { file ->
                val lower = file.name.orEmpty().lowercase(Locale.US)
                val match = EPISODE_CODE_REGEX.find(lower)
                val codeMatches = match != null &&
                    match.groupValues[1].toIntOrNull() == seasonNumber &&
                    match.groupValues[2].toIntOrNull() == episodeNumber
                val normEp = episodeTitle?.let(::normalizeTitle).orEmpty()
                val titleMatches = normEp.length >= 4 && normalizeTitle(lower).contains(normEp)
                codeMatches || titleMatches
            }
            if (exactEp.isNotEmpty()) exactEp else durationFiltered
        } else {
            durationFiltered
        }

        return if (preferLowBandwidth) {
            episodeMatched.minWithOrNull(
                compareBy<ArchiveFileDto>(
                    { !isLowBandwidthDerivative(it) },
                    { if (it.heightPx > 0) it.heightPx else Int.MAX_VALUE },
                    { if (it.sizeBytes > 0L) it.sizeBytes else Long.MAX_VALUE }
                )
            )
        } else {
            val nonLowBw = episodeMatched.filterNot(::isLowBandwidthDerivative)
                .ifEmpty { episodeMatched }
            nonLowBw.maxWithOrNull(
                compareBy<ArchiveFileDto>(
                    { formatQualityRank(it) },
                    { it.heightPx },
                    { it.lengthSeconds.toLong() },
                    { it.sizeBytes }
                )
            )
        }
    }

    private fun ArchiveMetadataResponseDto.isUnavailableOrRestricted(): Boolean {
        if (isDark == true) return true
        val restricted = metadata?.accessRestrictedItem
        return restricted.equals("true", ignoreCase = true) || restricted == "1"
    }

    private fun isLowBandwidthDerivative(file: ArchiveFileDto): Boolean {
        val name = file.name.orEmpty().lowercase(Locale.US)
        val format = file.format.orEmpty().lowercase(Locale.US)
        return name.endsWith("_512kb.mp4") || format.contains("512kb")
    }

    private fun formatQualityRank(file: ArchiveFileDto): Int {
        val format = file.format.orEmpty().lowercase(Locale.US)
        return when {
            format.contains("h.264 hd") || format.contains("1080") -> 5
            format == "h.264" || format == "mpeg4" -> 4
            format.contains("h.264") -> 3
            format.contains("h.264 ia") -> 2
            format.contains("512kb") -> 1
            else -> 2
        }
    }

    private fun buildQualityBadge(file: ArchiveFileDto, preferLowBandwidth: Boolean): String = when {
        file.heightPx >= 1080 -> "1080p MP4"
        file.heightPx >= 720 -> "720p MP4"
        file.heightPx >= 480 -> "480p MP4"
        file.heightPx > 0 -> "${file.heightPx}p MP4"
        preferLowBandwidth || isLowBandwidthDerivative(file) -> "SD MP4"
        else -> "MP4"
    }

    private fun isPlayableWebArchiveDerivative(name: String?): Boolean {
        val lower = name?.trim()?.lowercase(Locale.US).orEmpty()
        return lower.endsWith(".ogv") ||
            lower.endsWith(".webm") ||
            lower.endsWith(".mkv") ||
            lower.endsWith(".avi") ||
            lower.endsWith(".mpeg") ||
            lower.endsWith(".mpg") ||
            lower.endsWith(".mov") ||
            lower.endsWith(".m4v")
    }

    private fun sanitizeLucenePhrase(raw: String): String =
        LUCENE_SPECIAL_REGEX.replace(raw, " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()

    private fun normalizeTitle(raw: String): String {
        val decomposed = Normalizer.normalize(raw, Normalizer.Form.NFD)
        val noDiacritics = DIACRITICS_REGEX.replace(decomposed, "")
        return NON_ALNUM_REGEX.replace(noDiacritics.lowercase(Locale.US), " ")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
    }

    private fun stripTrailingYear(normalized: String): String =
        TRAILING_YEAR_REGEX.replace(normalized, "").trim()

    private fun stripLeadingArticle(normalized: String): String = when {
        normalized.startsWith("the ") && normalized.length > 4 -> normalized.removePrefix("the ")
        normalized.startsWith("a ") && normalized.length > 2 -> normalized.removePrefix("a ")
        normalized.startsWith("an ") && normalized.length > 3 -> normalized.removePrefix("an ")
        else -> normalized
    }

    private fun tokenize(normalized: String): List<String> =
        normalized.split(' ').filter { it.isNotBlank() }

    private fun isBenignSuffix(suffix: String): Boolean {
        if (suffix.isEmpty()) return true
        val tokens = tokenize(suffix)
        return tokens.isNotEmpty() && tokens.all { token ->
            token in BENIGN_SUFFIX_TOKENS || token.isFourDigitYear()
        }
    }

    private fun String.isFourDigitYear(): Boolean =
        length == 4 && all(Char::isDigit) && (toIntOrNull() ?: 0) in 1888..2099

    private fun extractFourDigitYear(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        return YEAR_EXTRACT_REGEX.find(raw)?.value
    }

    private fun containsWholePhrase(text: String, phrase: String): Boolean {
        val idx = text.indexOf(phrase)
        if (idx < 0) return false
        val beforeOk = idx == 0 || !text[idx - 1].isLetterOrDigit()
        val endIdx = idx + phrase.length
        val afterOk = endIdx >= text.length || !text[endIdx].isLetterOrDigit()
        return beforeOk && afterOk
    }

    private data class ScoredDoc(
        val doc: ArchiveDocDto,
        val score: Double
    )

    private companion object {
        const val CACHE_TTL_MS = 10L * 60_000L
        const val MAX_METADATA_CANDIDATES = 3
        const val MAX_YEAR_DELTA = 2
        const val MODERN_UNDATED_CUTOFF_YEAR = 1995
        const val MIN_VALID_MP4_BYTES = 512L * 1024L // 512 KB
        const val MIN_MOVIE_DURATION_SEC = 180.0 // Reject clips under 3 minutes for feature films

        val LUCENE_SPECIAL_REGEX = Regex("""[+\-&|!(){}\[\]^"~*?:\\/]""")
        val DIACRITICS_REGEX = Regex("""\p{InCombiningDiacriticalMarks}+""")
        val NON_ALNUM_REGEX = Regex("""[^a-z0-9\s]""")
        val WHITESPACE_REGEX = Regex("""\s+""")
        val TRAILING_YEAR_REGEX = Regex("""\s+(18\d{2}|19\d{2}|20\d{2})$""")
        val YEAR_EXTRACT_REGEX = Regex("""\b(18\d{2}|19\d{2}|20\d{2})\b""")
        val EPISODE_CODE_REGEX = Regex("""\bs?0*(\d{1,2})\s*[ex]\s*0*(\d{1,3})\b""")

        val STOP_WORDS = setOf("the", "a", "an", "of", "and", "in", "on", "to", "for", "at")

        val NOISE_KEYWORDS = listOf(
            "trailer",
            "teaser",
            "preview",
            "promo",
            "review",
            "reaction",
            "commentary",
            "interview",
            "behind the scenes",
            "making of",
            "soundtrack",
            "blooper",
            "deleted scene",
            "fan edit",
            "parody",
            "rifftrax"
        )

        val FILE_NOISE_KEYWORDS = listOf(
            "trailer",
            "teaser",
            "sample",
            "preview",
            "promo",
            "thumb"
        )

        val BENIGN_SUFFIX_TOKENS = setOf(
            "remastered",
            "restored",
            "restoration",
            "digitally",
            "digital",
            "colorized",
            "color",
            "colour",
            "colored",
            "bw",
            "hd",
            "4k",
            "uhd",
            "2k",
            "1080p",
            "720p",
            "480p",
            "sd",
            "hq",
            "full",
            "movie",
            "film",
            "feature",
            "public",
            "domain",
            "uncut",
            "unrated",
            "complete",
            "original",
            "classic",
            "version",
            "edition",
            "cut",
            "english",
            "subtitled",
            "subtitles",
            "subs",
            "cc",
            "dubbed",
            "archive",
            "internet",
            "free",
            "stream",
            "streaming",
            "vhs",
            "dvd",
            "bluray",
            "blu",
            "ray",
            "rip",
            "avi",
            "mp4",
            "mpeg4",
            "h264"
        )
    }
}
