package cn.sihaoran.ai.controller;

import cn.sihaoran.ai.common.ApiResponse;
import cn.sihaoran.ai.dto.llm.LlmModelResponse;
import cn.sihaoran.ai.service.LlmModelService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/models")
public class LlmModelController {

    private final LlmModelService llmModelService;

    public LlmModelController(LlmModelService llmModelService) {
        this.llmModelService = llmModelService;
    }

    @GetMapping
    public ApiResponse<List<LlmModelResponse>> list() {
        return ApiResponse.ok(llmModelService.listAvailableModels());
    }
}
