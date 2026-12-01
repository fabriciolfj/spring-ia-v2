package com.github.fabriciolfj.study.config;

import com.github.fabriciolfj.study.model.TodoUpdateEvent;
import org.springaicommunity.agent.advisors.AutoMemoryToolsAdvisor;
import org.springaicommunity.agent.common.task.subagent.SubagentType;
import org.springaicommunity.agent.tools.*;
import org.springaicommunity.agent.tools.task.TaskTool;
import org.springaicommunity.agent.tools.task.claude.ClaudeSubagentReferences;
import org.springframework.ai.anthropic.AnthropicChatOptions;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.ToolCallingAdvisor;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.session.DefaultSessionService;
import org.springframework.ai.session.InMemorySessionRepository;
import org.springframework.ai.session.SessionService;
import org.springframework.ai.session.advisor.SessionAdvisors;
import org.springframework.ai.tool.ToolCallback;
import org.springaicommunity.agent.tools.task.claude.ClaudeSubagentType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.Resource;

import java.util.List;

@Configuration
public class AgentConfig {

    @Value("${agent.tasks.paths}")
    private List<Resource> agentPaths;

    @Value("classpath:/prompts/AUTO_MEMORY_TOOLS_SYSTEM_PROMPT.md")
    Resource memorySystemPromptAutoMemoryTools;

    @Value("classpath:/prompts/AUTO_MEMORY_FILESYSTEM_TOOLS_SYSTEM_PROMPT.md")
    Resource memorySystemPromptFilesystemTools;

    @Value("${agent.memory.dir}")
    private String memoryDirectory;

   // @Bean
    //@Primary
    public ChatClient orchestratorChatClient(ChatClient.Builder chatClientBuilder) {

        SubagentType claudeType = ClaudeSubagentType.builder()
                .chatClientBuilder("default", chatClientBuilder.clone())
                .build();

        ToolCallback taskTool = TaskTool.builder()
                .subagentReferences(ClaudeSubagentReferences.fromResources(agentPaths))
                .subagentTypes(claudeType)
                .build();

        return chatClientBuilder.clone().defaultTools(taskTool)
                .build();
    }

    //@Bean
    ChatClient chatClientWithoutAutoMemoryTools(ChatModel chatModel) {
        return ChatClient
                .builder(chatModel)
                .defaultSystem(p -> p
                        .text(memorySystemPromptFilesystemTools)
                        .param("MEMORIES_ROOT_DIERCTORY", memoryDirectory))   // tells the agent where to write
                .defaultTools(
                        ShellTools.builder()
                                .build(),         // Bash — mkdir, ls, etc.
                        FileSystemTools.builder()
                                .build())    // Read, Write, Edit — memory file operations
                .defaultAdvisors(ToolCallingAdvisor.builder()
                        .build())
                .build();
    }

   // @Bean
    ChatClient chatClientWithMoreSystemPrompt(ChatModel chatModel) {
        return ChatClient
                .builder(chatModel)
                .defaultSystem(p -> p
                        .text(memorySystemPromptAutoMemoryTools)
                        .param("MEMORIES_ROOT_DIERCTORY", memoryDirectory))
                .defaultTools(
                        AutoMemoryTools.builder()
                                .memoriesDir(memoryDirectory)
                                .build(),
                        TodoWriteTool.builder()
                                .build())
                .defaultAdvisors(ToolCallingAdvisor.builder()
                        .build())
                .build();
    }

    @Bean("toolWrite")
    ChatClient chatClientToolWrite(ChatClient.Builder builder,
                                   SessionService sessionService,
                                   ApplicationEventPublisher publisher) {

        var todoTool = TodoWriteTool.builder()
                .todoEventHandler(event -> publisher.publishEvent(new TodoUpdateEvent(event.todos())))
                .build();

        return builder
                .defaultTools(todoTool)
                .defaultAdvisors(SessionAdvisors.builder(sessionService).build())
                .build();
    }

    @Bean
    @Primary
    ChatClient chatClient(ChatModel chatModel) {
        return ChatClient.builder(chatModel)
                .defaultAdvisors(AutoMemoryToolsAdvisor.builder()
                        .memoriesRootDirectory(memoryDirectory).build(),
                        MessageChatMemoryAdvisor.builder(MessageWindowChatMemory.builder()
                                //.maxMessages(10000)
                                .build())
                                .build(),
                        ToolCallingAdvisor.builder()
                                .build())
                .build();
    }

    //@Bean
    ChatClient chatClientSkill(ChatModel chatModel) {
        var skillRootDirectory = ".claude/skills";
        return ChatClient
                .builder(chatModel)
                .defaultTools(SkillsTool
                        .builder()
                        .addSkillsDirectory(skillRootDirectory)
                        .build(),
                        FileSystemTools
                                .builder()
                                .allowedDirectory(skillRootDirectory)
                                .build(),
                        ShellTools.builder().build())
                .build();
    }

    @Bean
    SessionService sessionService() {
        return DefaultSessionService.builder()
                .sessionRepository(InMemorySessionRepository.builder().build())
                .build();
    }
    @Bean("agent")
    ChatClient mainAgent(ChatClient.Builder defaultBuilder) {

        var haiku = defaultBuilder.clone()
                .defaultOptions(AnthropicChatOptions.builder().model("claude-haiku-5-5"));
        var opus = defaultBuilder.clone()
                .defaultOptions(AnthropicChatOptions.builder().model("claude-opus-5-5"));

        var claudeType = ClaudeSubagentType.builder()
                .chatClientBuilder("default", defaultBuilder)
                .chatClientBuilder("haiku", haiku)
                .chatClientBuilder("opus", opus)
                .build();

        ToolCallback taskTool = TaskTool.builder()
                .subagentTypes(claudeType)
                .subagentReferences(ClaudeSubagentReferences.fromRootDirectory("src/main/resources/agents"))
                .build();

        return defaultBuilder.clone()
                .defaultTools(taskTool)
                .build();
    }
}