package com.team.collaboration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.converter.json.MappingJackson2HttpMessageConverter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerAdapter;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("web-test")
class HealthEndpointTest {

    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private org.springframework.jdbc.core.simple.JdbcClient database;

    // This profile exercises HTTP and Jackson without a database.
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.team.collaboration.repository.ConversationRepository conversations;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.team.collaboration.repository.ConversationParticipantRepository participants;
    @org.springframework.test.context.bean.override.mockito.MockitoBean
    private com.team.collaboration.repository.MessageRepository messages;

    @Autowired
    private TestRestTemplate http;

    @Autowired
    private RequestMappingHandlerAdapter handlerAdapter;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    void healthEndpointReturnsJsonOverHttp() throws Exception {
        var response = http.getForEntity("/api/collaboration/health", String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(MediaType.APPLICATION_JSON.isCompatibleWith(
                response.getHeaders().getContentType())).isTrue();
        var json = objectMapper.readTree(response.getBody());
        assertThat(json.get("service").asText()).isEqualTo("collaboration-service");
        assertThat(json.get("status").asText()).isEqualTo("UP");
    }

    @Test
    void springMvcUsesJacksonWithoutGsonConverter() {
        var converters = handlerAdapter.getMessageConverters();

        assertThat(converters)
                .anyMatch(converter -> converter instanceof MappingJackson2HttpMessageConverter);
        assertThat(converters)
                .noneMatch(converter -> converter.getClass().getName().contains("Gson"));
    }
}
