package com.aireview.search;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "ai-review.search.elasticsearch")
public record NoteSearchProperties(String host, int port, String indexName) { }
