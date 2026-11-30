package cn.sihaoran.ai.dto.conversation;

import jakarta.validation.constraints.Size;

public class CreateConversationRequest {

    @Size(max = 200, message = "标题最多 200 字")
    private String title;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}
