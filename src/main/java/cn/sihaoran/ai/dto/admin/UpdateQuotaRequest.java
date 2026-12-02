package cn.sihaoran.ai.dto.admin;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public class UpdateQuotaRequest {

    @NotNull(message = "tokenQuota 不能为空")
    @Min(value = 0, message = "tokenQuota 不能为负数")
    private Long tokenQuota;

    public Long getTokenQuota() {
        return tokenQuota;
    }

    public void setTokenQuota(Long tokenQuota) {
        this.tokenQuota = tokenQuota;
    }
}
