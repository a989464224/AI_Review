package com.aireview.config;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.ElasticsearchTransport;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import com.aireview.search.NoteSearchProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(NoteSearchProperties.class)
public class ElasticsearchConfig {
    @Bean(destroyMethod = "close")
    RestClient elasticsearchRestClient(NoteSearchProperties properties) {
        return RestClient.builder(new HttpHost(properties.host(), properties.port(), "http")).build();
    }

    @Bean(destroyMethod = "close")
    ElasticsearchTransport elasticsearchTransport(RestClient client, ObjectMapper objectMapper) {
        // 复用 Spring 的 ObjectMapper（含 JavaTimeModule），否则 LocalDateTime 序列化会失败
        return new RestClientTransport(client, new JacksonJsonpMapper(objectMapper));
    }

    @Bean
    ElasticsearchClient elasticsearchClient(ElasticsearchTransport transport) {
        return new ElasticsearchClient(transport);
    }
}
