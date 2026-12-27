package com.mangadost.app

data class FeedItem(val manga: Manga, val newChapters: List<Chapter>)

suspend fun computeFeed(): List<FeedItem> {
    val out = ArrayList<FeedItem>()
    for (m in Library.items.toList()) {
        val chapters = try {
            MangaApi.chapters(m.source, m.id)
        } catch (e: Exception) {
            emptyList()
        }
        if (chapters.isEmpty()) continue
        val lastRead = History.find(m.source, m.id)?.chapterId
        val idx = chapters.indexOfFirst { it.id == lastRead }
        val fresh = if (idx >= 0) chapters.subList(idx + 1, chapters.size) else chapters
        if (fresh.isNotEmpty()) out.add(FeedItem(m, fresh))
    }
    return out
}
