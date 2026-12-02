package cn.sihaoran.ai.llm;

public record LlmUsage(long promptTokens, long completionTokens, long totalTokens) {

    public static LlmUsage ofTotal(long totalTokens) {
        long safe = Math.max(0L, totalTokens);
        return new LlmUsage(0L, 0L, safe);
    }

    public static LlmUsage estimateFromText(String promptApprox, String completion) {
        long prompt = estimateTokens(promptApprox);
        long completionTokens = estimateTokens(completion);
        return new LlmUsage(prompt, completionTokens, prompt + completionTokens);
    }

    public static long estimateTokens(String text) {
        if (text == null || text.isEmpty()) {
            return 0L;
        }
        // 粗估：约 4 字符 ≈ 1 token，至少计 1
        return Math.max(1L, (text.length() + 3L) / 4L);
    }
}
