package cn.sihaoran.ai.llm;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.config.AppProperties;
import cn.sihaoran.ai.service.LlmModelService;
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
 * OpenAI Chat Completions 兼容客户端（图灵 / 智谱 / 通义 / DeepSeek 等均可）。
 * 强制 HTTP/1.1，避免 HTTP/2 缓冲导致前端长时间无首包。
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
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(properties.getLlm().getConnectTimeout())
                .build();
    }

    public LlmUsage streamChat(LlmModelService.ResolvedEndpoint endpoint,
                               List<LlmChatMessage> messages,
                               Consumer<String> onDelta) {
        AppProperties.Provider provider = endpoint.provider();
        if (!StringUtils.hasText(provider.getApiKey())) {
            throw new BusinessException(500, "大模型 API Key 未配置");
        }
        if (!StringUtils.hasText(provider.getBaseUrl())) {
            throw new BusinessException(500, "大模型 baseUrl 未配置");
        }

        String url = trimTrailingSlash(provider.getBaseUrl()) + "/chat/completions";
        long started = System.currentTimeMillis();
        try {
            // 默认不带 stream_options：多数兼容网关首包更快，也避免个别服务拒识后整段重试
            boolean wantUsage = Boolean.TRUE.equals(provider.getIncludeStreamUsage());
            HttpResponse<InputStream> response = sendStreamRequest(url, endpoint, messages, wantUsage);
            if (wantUsage && response.statusCode() == 400) {
                String err = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
                log.info("LLM rejected stream_options, retry without. body={}", err);
                response = sendStreamRequest(url, endpoint, messages, false);
            }
            if (response.statusCode() >= 400) {
                String err = new String(response.body().readAllBytes(), StandardCharsets.UTF_8);
                log.warn("LLM HTTP {} model={}: {}", response.statusCode(), endpoint.modelId(), err);
                throw new BusinessException(502, mapProviderError(response.statusCode(), err));
            }

            StringBuilder completion = new StringBuilder();
            LlmUsage usage = null;
            Long firstTokenAt = null;
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(response.body(), StandardCharsets.UTF_8), 256)) {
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
                    ParsedChunk chunk = parseChunk(data);
                    if (chunk.usage() != null) {
                        usage = chunk.usage();
                    }
                    if (StringUtils.hasText(chunk.delta())) {
                        if (firstTokenAt == null) {
                            firstTokenAt = System.currentTimeMillis() - started;
                            log.info("LLM first token model={} provider={} {}ms",
                                    endpoint.modelId(), endpoint.providerId(), firstTokenAt);
                        }
                        completion.append(chunk.delta());
                        onDelta.accept(chunk.delta());
                    }
                }
            }

            log.info("LLM stream done model={} total={}ms chars={}",
                    endpoint.modelId(),
                    System.currentTimeMillis() - started,
                    completion.length());

            if (usage != null && usage.totalTokens() > 0) {
                return usage;
            }
            String promptApprox = approximatePrompt(messages);
            return LlmUsage.estimateFromText(promptApprox, completion.toString());
        } catch (BusinessException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            // 例如 SSE 客户端断开时 ChatService 抛出的中断异常，原样上抛
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new BusinessException(502, "调用大模型被中断");
        } catch (Exception ex) {
            log.error("LLM stream failed, model={}", endpoint.modelId(), ex);
            throw new BusinessException(502, "调用大模型失败，请稍后重试");
        }
    }

    private HttpResponse<InputStream> sendStreamRequest(String url,
                                                        LlmModelService.ResolvedEndpoint endpoint,
                                                        List<LlmChatMessage> messages,
                                                        boolean includeUsageOption) throws Exception {
        AppProperties.Llm llm = properties.getLlm();
        Map<String, Object> body = new HashMap<>();
        body.put("model", endpoint.modelId());
        body.put("messages", messages);
        body.put("stream", true);
        if (includeUsageOption) {
            body.put("stream_options", Map.of("include_usage", true));
        }
        byte[] payload = objectMapper.writeValueAsBytes(body);
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(llm.getReadTimeout())
                .version(HttpClient.Version.HTTP_1_1)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + endpoint.provider().getApiKey())
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .header(HttpHeaders.ACCEPT, MediaType.TEXT_EVENT_STREAM_VALUE)
                .POST(HttpRequest.BodyPublishers.ofByteArray(payload))
                .build();
        return httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
    }

    private static String approximatePrompt(List<LlmChatMessage> messages) {
        if (messages == null || messages.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (LlmChatMessage m : messages) {
            if (m != null && m.content() != null) {
                sb.append(m.content());
            }
        }
        return sb.toString();
    }

    private ParsedChunk parseChunk(String data) throws Exception {
        JsonNode root = objectMapper.readTree(data);
        LlmUsage usage = extractUsage(root.path("usage"));

        String deltaText = null;
        JsonNode choices = root.path("choices");
        if (choices.isArray() && !choices.isEmpty()) {
            JsonNode delta = choices.get(0).path("delta");
            if (delta.hasNonNull("content")) {
                deltaText = delta.get("content").asText();
            } else {
                JsonNode message = choices.get(0).path("message");
                if (message.hasNonNull("content")) {
                    deltaText = message.get("content").asText();
                }
            }
        }
        return new ParsedChunk(deltaText, usage);
    }

    private static LlmUsage extractUsage(JsonNode usageNode) {
        if (usageNode == null || usageNode.isMissingNode() || usageNode.isNull()) {
            return null;
        }
        long prompt = usageNode.path("prompt_tokens").asLong(0L);
        long completion = usageNode.path("completion_tokens").asLong(0L);
        long total = usageNode.path("total_tokens").asLong(0L);
        if (total <= 0 && (prompt > 0 || completion > 0)) {
            total = prompt + completion;
        }
        if (total <= 0 && prompt <= 0 && completion <= 0) {
            return null;
        }
        return new LlmUsage(prompt, completion, total);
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

    private record ParsedChunk(String delta, LlmUsage usage) {
    }
}
