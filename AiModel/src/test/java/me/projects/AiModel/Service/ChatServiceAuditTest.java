package me.projects.AiModel.Service;

import me.projects.AiModel.DTO.UserAuditEventDTO;
import me.projects.AiModel.DTO.UserCredituseDTO;
import me.projects.AiModel.Kafka.AuditEventPublisher;
import me.projects.AiModel.Kafka.TokenEventPublisher;
import me.projects.AiModel.Kafka.TokenLogsPublisher;
import me.projects.AiModel.Repository.llm_blocked_words;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.vectorstore.VectorStore;
import reactor.core.publisher.Flux;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChatServiceAuditTest {

    @Mock
    private ChatClient promptChatClient;
    @Mock
    private ChatClient codingChatClient;
    @Mock
    private llm_blocked_words llmBlockedWords;
    @Mock
    private ChatMemory chatMemory;
    @Mock
    private CraftingUserContext craftingUserContext;
    @Mock
    private VectorStore vectorStore;
    @Mock
    private TokenEventPublisher tokenEventPublisher;
    @Mock
    private TokenLogsPublisher tokenLogsPublisher;
    @Mock
    private AuditEventPublisher auditEventPublisher;

    @Test
    void eventPublishersAndChatMemorySerializeCorrelatedActivityId() {
        ChatService chatService = spy(new ChatService(
                promptChatClient,
                codingChatClient,
                llmBlockedWords,
                chatMemory,
                craftingUserContext,
                vectorStore,
                tokenEventPublisher,
                tokenLogsPublisher,
                auditEventPublisher,
                new ObjectMapper()
        ));

        doReturn("compressed prompt").when(chatService).Chat_with_Prompt_Model("help", "user-77");
        when(llmBlockedWords.FetchListWords()).thenReturn(List.of());
        when(chatMemory.get("user-77")).thenReturn(List.of(
                new UserMessage("help"),
                new AssistantMessage("compressed prompt")
        ));

        ChatClient.Builder clonedBuilder = mock(ChatClient.Builder.class);
        ChatClient clonedClient = mock(ChatClient.class);
        when(codingChatClient.mutate()).thenReturn(clonedBuilder);
        when(clonedBuilder.clone()).thenReturn(clonedBuilder);
        when(clonedBuilder.build()).thenReturn(clonedClient);

        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.StreamResponseSpec streamResponseSpec = mock(ChatClient.StreamResponseSpec.class);
        when(codingChatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.advisors(any(org.springframework.ai.chat.client.advisor.api.Advisor[].class)))
                .thenReturn(requestSpec);
        when(requestSpec.advisors(any(java.util.function.Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.system(any(java.util.function.Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(java.util.function.Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.content()).thenReturn(Flux.just("Use ", "try-with-resources."));

        List<String> chunks = chatService.Chat_With_Model_Code("help", "user-77").collectList().block();
        assertThat(chunks).containsExactly("Use ", "try-with-resources.");

        ArgumentCaptor<UserCredituseDTO> creditCaptor = ArgumentCaptor.forClass(UserCredituseDTO.class);
        verify(tokenEventPublisher).publishTokenEvent(creditCaptor.capture());

        ArgumentCaptor<UserAuditEventDTO> auditCaptor = ArgumentCaptor.forClass(UserAuditEventDTO.class);
        verify(auditEventPublisher, times(2)).publishAuditEvent(auditCaptor.capture());

        UserAuditEventDTO completedEvent = auditCaptor.getAllValues().get(1);
        assertThat(completedEvent.getActivityId()).isEqualTo(creditCaptor.getValue().getActivityId());
        assertThat(completedEvent.getUserId()).isEqualTo("user-77");
        assertThat(completedEvent.getActivityType()).isEqualTo("CHAT");
        assertThat(completedEvent.getTokenUsedNow()).isEqualByComparingTo("0.1");
        assertThat(completedEvent.getUserPrompt()).isEqualTo("help");
        assertThat(completedEvent.getAiResponse()).isEqualTo("Use try-with-resources.");
        assertThat(completedEvent.getUserChatHistory()).contains("ASSISTANT_CODE_MENTOR", "Use try-with-resources.");
    }

    @Test
    void doesNotBillCreditsWhenStreamErrors() {
        ChatService chatService = spy(new ChatService(
                promptChatClient,
                codingChatClient,
                llmBlockedWords,
                chatMemory,
                craftingUserContext,
                vectorStore,
                tokenEventPublisher,
                tokenLogsPublisher,
                auditEventPublisher,
                new ObjectMapper()
        ));

        doReturn("compressed prompt").when(chatService).Chat_with_Prompt_Model("help", "user-77");
        when(llmBlockedWords.FetchListWords()).thenReturn(List.of());

        ChatClient.Builder clonedBuilder = mock(ChatClient.Builder.class);
        ChatClient clonedClient = mock(ChatClient.class);
        when(codingChatClient.mutate()).thenReturn(clonedBuilder);
        when(clonedBuilder.clone()).thenReturn(clonedBuilder);
        when(clonedBuilder.build()).thenReturn(clonedClient);

        ChatClient.ChatClientRequestSpec requestSpec = mock(ChatClient.ChatClientRequestSpec.class);
        ChatClient.StreamResponseSpec streamResponseSpec = mock(ChatClient.StreamResponseSpec.class);
        when(codingChatClient.prompt()).thenReturn(requestSpec);
        when(requestSpec.advisors(any(org.springframework.ai.chat.client.advisor.api.Advisor[].class)))
                .thenReturn(requestSpec);
        when(requestSpec.advisors(any(java.util.function.Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.system(any(java.util.function.Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.user(any(java.util.function.Consumer.class))).thenReturn(requestSpec);
        when(requestSpec.stream()).thenReturn(streamResponseSpec);
        when(streamResponseSpec.content()).thenReturn(Flux.error(new RuntimeException("Upstream LLM failure")));

        org.assertj.core.api.Assertions.assertThatThrownBy(() ->
                chatService.Chat_With_Model_Code("help", "user-77").collectList().block())
                .isInstanceOf(RuntimeException.class);

        verifyNoInteractions(tokenEventPublisher, tokenLogsPublisher);
    }
}
