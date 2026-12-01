package com.github.fabriciolfj.study.controller;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/codereview")
public class CodeReviewController {

    private final ChatClient chatClient;


    public CodeReviewController(
            @Qualifier("agent") ChatClient chatClient) {
        this.chatClient = chatClient;
    }

    record AgentRequest(String prompt) {}
    record AgentResponse(String content) {}

    @PostMapping
    AgentResponse ask(@RequestBody AgentRequest req) {
        String content = chatClient.prompt()
                .user(req.prompt())
                .call()
                .content();
        return new AgentResponse(content);
    }
}
