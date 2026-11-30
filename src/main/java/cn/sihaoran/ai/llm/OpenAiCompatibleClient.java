package cn.sihaoran.ai.llm;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.config.AppProperties;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * OpenAI Chat Completions 兼容客户端（智谱 / 通义 / DeepSeek 等均可）。
 * 流式：读取 text/event-stream，解析 data: {...} 中的 delta.content。
 */
@Component
public class OpenAiCompatibleClient {

    private static final Logger log = LoggerFactory.getLogger(OpenAiCompatibleClient.class);

    private final AppProperties properties;
    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public OpenAiCompatibleClient(AppProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.getLlm().getConnectTimeout())
                .build();
    }

    public void streamChat(List<LlmChatMessage> messages, Consumer<String> onDelta) {
        AppProperties.Llm llm = properties.getLlm();
        if (!StringUtils.hasText(llm.getApiKey())) {
            throw new BusinessException(500, "大模型 API Key 未配置，请设置 LLM_API_KEY");
        }
        if (!StringUtils.hasText(llm.getBaseUrl())) {
            throw new BusinessException(500, "大模型 baseUrl 未配置");
        }

        String url = trimTrailingSlash(llm.getBaseUrl()) + "/chat/completions";
        Map<String, Object> body = new HashMap<>();
        body.put("model", llm.getModel());
        body.put("messages", messages);
        body.put("stream", true);

        try {
            byte[] payload = objectMapper.writeValueAsBytes(body);
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(llm.getReadTimeout())
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + llm.getApiKey())
                    .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                    .header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(payload))
                    .build();

            HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
            if (response.statusCode() >= 400) {
                String err = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
                log.warn("LLM HTTP {}: {}", response.statusCode(), err);
                throw new BusinessException(502, mapProviderError(response.statusCode(), err));
            }

            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.body(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (line.isEmpty() || line.startsWith(":")) {
                        continue;
                    }
                    if (!line.startsWith("data:")) {
                        continue;
                    }
                    String data = line.substring(5).trim();
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    String delta = extractDelta(data);
                    if (StringUtils.hasText(delta)) {
                        onDelta.accept(delta);
                    }
                }
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(502, "调用大模型被中断");
        } catch (Exception ex) {
            log.error("LLM stream failed", ex);
            throw new BusinessException(502, "调用大模型失败，请稍后重试");
        }
    }

    private String extractDelta(String data) throws Exception {
        JsonNode root = objectMapper.readTree(data);
        JsonNode choices = root.path("choices");
        if (!choices.isArray() || choices.isEmpty()) {
            return null;
        }
        JsonNode delta = choices.get(0).path("delta");
        if (delta.hasNonNull("content")) {
            return delta.get("content").asText();
        }
        // 部分兼容实现把内容放在 message.content
        JsonNode message = choices.get(0).path("message");
        if (message.hasNonNull("content")) {
            return message.get("content").asText();
        }
        return null;
    }

    private String mapProviderError(int status, String body) {
        if (status == 401 || status == 403) {
            return "大模型鉴权失败，请检查 API Key";
        }
        if (status == 429) {
            return "大模型请求过于频繁，请稍后重试";
        }
        if (body != null && body.length() > 200) {
            return "大模型服务异常 (" + status + ")";
        }
        return "大模型服务异常 (" + status + ")" + (StringUtils.hasText(body) ? ": " + body : "");
    }

    private static String trimTrailingSlash(String url) {
        if (url.endsWith("/")) {
            return url.substring(0, url.length() - 1);
        }
        return url;
    }
}
