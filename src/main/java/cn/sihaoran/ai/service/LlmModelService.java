package cn.sihaoran.ai.service;

import cn.sihaoran.ai.common.BusinessException;
import cn.sihaoran.ai.config.AppProperties;
import cn.sihaoran.ai.dto.llm.LlmModelResponse;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Service
public class LlmModelService {

    private final AppProperties appProperties;

    public LlmModelService(AppProperties appProperties) {
        this.appProperties = appProperties;
    }

    public List<LlmModelResponse> listAvailableModels() {
        String defaultId = resolveDefaultModelId();
        List<LlmModelResponse> result = new ArrayList<>();
        for (AppProperties.ModelOption option : appProperties.getLlm().getModels()) {
            if (option == null || !option.isEnabled() || !StringUtils.hasText(option.getId())) {
                continue;
            }
            Optional<ResolvedEndpoint> endpoint = resolveEndpoint(option.getId());
            if (endpoint.isEmpty()) {
                continue;
            }
            AppProperties.Provider provider = endpoint.get().provider();
            result.add(new LlmModelResponse(
                    option.getId(),
                    StringUtils.hasText(option.getName()) ? option.getName() : option.getId(),
                    endpoint.get().providerId(),
                    StringUtils.hasText(provider.getLabel()) ? provider.getLabel() : endpoint.get().providerId(),
                    option.getId().equals(defaultId)
            ));
        }
        return result;
    }

    public ResolvedEndpoint requireEndpoint(String requestedModelId) {
        String modelId = StringUtils.hasText(requestedModelId) ? requestedModelId.trim() : resolveDefaultModelId();
        return resolveEndpoint(modelId)
                .orElseThrow(() -> new BusinessException("不支持的模型: " + modelId));
    }

    public String resolveDefaultModelId() {
        String configured = appProperties.getLlm().getDefaultModel();
        if (StringUtils.hasText(configured) && resolveEndpoint(configured.trim()).isPresent()) {
            return configured.trim();
        }
        return listAvailableModels().stream()
                .findFirst()
                .map(LlmModelResponse::id)
                .orElseThrow(() -> new BusinessException(500, "未配置可用的大模型，请检查 API Key"));
    }

    private Optional<ResolvedEndpoint> resolveEndpoint(String modelId) {
        if (!StringUtils.hasText(modelId)) {
            return Optional.empty();
        }
        AppProperties.ModelOption option = appProperties.getLlm().getModels().stream()
                .filter(m -> m != null && modelId.equals(m.getId()) && m.isEnabled())
                .findFirst()
                .orElse(null);
        if (option == null || !StringUtils.hasText(option.getProvider())) {
            return Optional.empty();
        }
        AppProperties.Provider provider = appProperties.getLlm().getProviders().get(option.getProvider());
        if (provider == null
                || !StringUtils.hasText(provider.getBaseUrl())
                || !StringUtils.hasText(provider.getApiKey())) {
            return Optional.empty();
        }
        return Optional.of(new ResolvedEndpoint(option.getId(), option.getProvider(), provider));
    }

    public record ResolvedEndpoint(String modelId, String providerId, AppProperties.Provider provider) {
    }
}
