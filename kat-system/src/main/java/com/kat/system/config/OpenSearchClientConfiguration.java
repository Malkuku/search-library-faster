package com.kat.system.config;

import org.apache.hc.client5.http.auth.AuthScope;
import org.apache.hc.client5.http.auth.UsernamePasswordCredentials;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.auth.BasicCredentialsProvider;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManagerBuilder;
import org.apache.hc.client5.http.ssl.ClientTlsStrategyBuilder;
import org.apache.hc.client5.http.ssl.NoopHostnameVerifier;
import org.apache.hc.core5.http.HttpHost;
import org.apache.hc.core5.ssl.SSLContextBuilder;
import org.apache.hc.core5.util.Timeout;
import org.opensearch.client.opensearch.OpenSearchClient;
import org.opensearch.client.transport.OpenSearchTransport;
import org.opensearch.client.transport.httpclient5.ApacheHttpClient5TransportBuilder;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.net.ssl.SSLContext;
import java.net.URI;

@Configuration
public class OpenSearchClientConfiguration {

    private static final Logger log = LoggerFactory.getLogger(OpenSearchClientConfiguration.class);

    @Bean
    OpenSearchClient openSearchClient(OpenSearchTransport transport) {
        return new OpenSearchClient(transport);
    }

    @Bean(destroyMethod = "close")
    OpenSearchTransport openSearchTransport(OpenSearchProperties properties) throws Exception {
        properties.validate();
        URI uri = URI.create(properties.getUrl());
        HttpHost host = new HttpHost(uri.getScheme(), uri.getHost(), uri.getPort());
        BasicCredentialsProvider credentials = new BasicCredentialsProvider();
        if (properties.getUsername() != null && !properties.getUsername().isBlank()) {
            credentials.setCredentials(
                    new AuthScope(host),
                    new UsernamePasswordCredentials(properties.getUsername(), properties.getPassword().toCharArray())
            );
        }

        ConnectionConfig connectionConfig = ConnectionConfig.custom()
                .setConnectTimeout(Timeout.ofMilliseconds(properties.getConnectTimeout().toMillis()))
                .setSocketTimeout(Timeout.ofMilliseconds(properties.getSocketTimeout().toMillis()))
                .build();
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectionRequestTimeout(Timeout.ofMilliseconds(properties.getConnectTimeout().toMillis()))
                .setConnectTimeout(Timeout.ofMilliseconds(properties.getConnectTimeout().toMillis()))
                .setResponseTimeout(Timeout.ofMilliseconds(properties.getSocketTimeout().toMillis()))
                .build();
        ApacheHttpClient5TransportBuilder builder = ApacheHttpClient5TransportBuilder.builder(host);
        builder.setHttpClientConfigCallback(httpClientBuilder -> {
            PoolingAsyncClientConnectionManagerBuilder connectionManager =
                    PoolingAsyncClientConnectionManagerBuilder.create()
                            .setDefaultConnectionConfig(connectionConfig);
            if (properties.getSsl().isTrustAll()) {
                log.warn("OpenSearch TLS trust-all is enabled. This is intended for development only.");
                try {
                    SSLContext sslContext = SSLContextBuilder.create()
                            .loadTrustMaterial(null, (certificateChain, authType) -> true)
                            .build();
                    connectionManager.setTlsStrategy(ClientTlsStrategyBuilder.create()
                            .setSslContext(sslContext)
                            .setHostnameVerifier(NoopHostnameVerifier.INSTANCE)
                            .buildAsync());
                } catch (Exception exception) {
                    throw new IllegalStateException("Failed to configure OpenSearch development TLS", exception);
                }
            }
            return httpClientBuilder
                    .setDefaultRequestConfig(requestConfig)
                    .setDefaultCredentialsProvider(credentials)
                    .setConnectionManager(connectionManager.build());
        });
        return builder.build();
    }
}
