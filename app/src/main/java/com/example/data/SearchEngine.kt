package com.example.data

enum class SearchEngine(
    val id: String,
    val displayName: String,
    val searchPrefix: String,
    val domainLabel: String,
) {
    GOOGLE(
        id = "google",
        displayName = "Google",
        searchPrefix = "https://www.google.com/search?q=",
        domainLabel = "google.com",
    ),
    DUCKDUCKGO(
        id = "duckduckgo",
        displayName = "DuckDuckGo",
        searchPrefix = "https://duckduckgo.com/?q=",
        domainLabel = "duckduckgo.com",
    ),
    BRAVE(
        id = "brave",
        displayName = "Brave Search",
        searchPrefix = "https://search.brave.com/search?q=",
        domainLabel = "search.brave.com",
    ),
    BING(
        id = "bing",
        displayName = "Bing",
        searchPrefix = "https://www.bing.com/search?q=",
        domainLabel = "bing.com",
    ),
    ECOSIA(
        id = "ecosia",
        displayName = "Ecosia",
        searchPrefix = "https://www.ecosia.org/search?q=",
        domainLabel = "ecosia.org",
    ),
    WIKIPEDIA(
        id = "wikipedia",
        displayName = "Wikipedia",
        searchPrefix = "https://en.wikipedia.org/w/index.php?search=",
        domainLabel = "wikipedia.org",
    ),
    ;

    companion object {
        fun fromId(id: String?): SearchEngine =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GOOGLE
    }
}
