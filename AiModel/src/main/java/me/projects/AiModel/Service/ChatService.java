package me.projects.AiModel.Service;

import lombok.extern.slf4j.Slf4j;
import me.projects.AiModel.DTO.*;
import me.projects.AiModel.Kafka.AuditEventPublisher;
import me.projects.AiModel.Kafka.TokenEventPublisher;
import me.projects.AiModel.Kafka.TokenLogsPublisher;
import me.projects.AiModel.Repository.llm_blocked_words;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.client.advisor.SafeGuardAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.Message;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.preretrieval.query.transformation.RewriteQueryTransformer;
import org.springframework.ai.rag.preretrieval.query.transformation.TranslationQueryTransformer;
import org.springframework.ai.rag.retrieval.search.VectorStoreDocumentRetriever;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.SignalType;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
@Slf4j
public class ChatService implements ChatServiceModel {
    private final ChatClient codingChatClient;
    private final ChatClient promptChatClient;
    @Value("classpath:prompts/userTokenprompt.st")
    private Resource userTokenPrompt;
    @Value("classpath:prompts/userTokenSystem.st")
    private Resource userTokenSystem;
    @Value("classpath:prompts/System_Debug_code.st")
    private Resource SystemDebugCode;
    @Value("classpath:prompts/User_Request.st")
    private Resource userRequestCode;
    private final llm_blocked_words llmBlockedWords;
    private final ChatMemory chatMemory;
    @Value("classpath:prompts/UserTokenPromptString.st")
    private Resource userTokenPromptString;
    @Value("classpath:prompts/UserRequestString.st")
    private Resource userRequestString;
    private final VectorStore vectorStore;
    private final CraftingUserContext craftingUserContext;
    private final TokenEventPublisher tokenEventPublisher;
    private final TokenLogsPublisher tokenLogsPublisher;
    private final AuditEventPublisher auditEventPublisher;
    private final ObjectMapper objectMapper;

    public ChatService(
            @Qualifier("PromptChatClient") ChatClient promptChatClient,
            @Qualifier("CodingChatClient") ChatClient codingChatClient,
            llm_blocked_words llmBlockedWords,
            ChatMemory chatMemory,
            CraftingUserContext craftingUserContext,
            VectorStore vectorStore,
            TokenEventPublisher tokenEventPublisher,
            TokenLogsPublisher tokenLogsPublisher,
            AuditEventPublisher auditEventPublisher,
            ObjectMapper objectMapper) {
        this.promptChatClient = promptChatClient;
        this.codingChatClient = codingChatClient;
        this.llmBlockedWords = llmBlockedWords;
        this.chatMemory = chatMemory;
        this.craftingUserContext = craftingUserContext;
        this.vectorStore = vectorStore;
        this.tokenEventPublisher = tokenEventPublisher;
        this.tokenLogsPublisher = tokenLogsPublisher;
        this.auditEventPublisher = auditEventPublisher;
        this.objectMapper = objectMapper;
    }
    private  Map<String,Object> getMapInfo(String code,String userInput){
        Map<String,Object> promptmap= new HashMap<>();
        promptmap.put("code",code);
        promptmap.put("userInputs",userInput);
        return promptmap;
    }
    private  CodeUserPrompt guestWindowPrompt(GuestUserRequest guestUserRequest){
        String code=guestUserRequest.getCode();
        String UserInput=guestUserRequest.getUserInput();
        return promptChatClient.prompt()
                .system(sys->sys.text(this.userTokenSystem))
                .user(u->u.text(this.userTokenPrompt).params(getMapInfo(code,UserInput)))
                .call().entity(CodeUserPrompt.class);
    }
    public Flux<String> guestModelCode(GuestUserRequest guestUserRequest){
        String activityId=UUID.randomUUID().toString();
        CodeUserPrompt codeUserPrompt1=guestWindowPrompt(guestUserRequest);
        String code=guestUserRequest.getCode();
        String userInput=guestUserRequest.getUserInput();
        publishAuditSnapshot(activityId,"Guest","CODE_CHAT","0"
                ,guestUserRequest.getUserInput(),guestUserRequest.getCode(),null);
        Flux<String> responseFlux=codingChatClient.prompt()
                .advisors(
                        new SafeGuardAdvisor(llmBlockedWords.FetchListWords())
                )
                .system(sys -> sys.text(this.SystemDebugCode))
                .user(u -> u.text(this.userRequestCode)
                        .params(getMapInfo(code,userInput)))
                .stream().content();
        return trackStreamAudit(
                responseFlux,
                activityId,
                "Guest",
                "CODE_CHAT",
                "0",
                guestUserRequest.getUserInput(),
                guestUserRequest.getCode()
        );
    }
    @Override
    public CodeUserPrompt Chat_with_Prompt_Model(CodeRequestDto codeRequestDto) {
        String userid=codeRequestDto.getUsernameSubject();
        String code = codeRequestDto.getCode();
        craftingUserContext.UserContext(userid);
        String userInputs = codeRequestDto.getUserInputs();
        return promptChatClient.prompt()
                .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .advisors(adv -> adv.param("chat_memory_conversation_id", userid))
                .system(sys -> sys.text(this.userTokenSystem))
                .user(u -> u.text(this.userTokenPrompt)
                        .param("code", code)
                        .param("userInputs", userInputs))
                .call().entity(CodeUserPrompt.class);
    }

    @Override
    public String Chat_with_Prompt_Model(String input, String userid) {
        craftingUserContext.UserContext(userid);
        return promptChatClient.prompt()
                .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .advisors(adv -> adv.param("chat_memory_conversation_id", userid))
                .system(sys -> sys.text(this.userTokenSystem))
                .user(u -> u.text(this.userTokenPromptString)
                        .param("userInputs", input))
                .call().content();
    }

    @Override
    public Flux<String> Chat_With_Model_Code(CodeRequestDto codeRequestDto) {
        String userid=codeRequestDto.getUsernameSubject();
        String activityId = UUID.randomUUID().toString();
        String credits = "0.5";

        CodeUserPrompt codeUserPrompt = Chat_with_Prompt_Model(codeRequestDto);
        String code = codeUserPrompt.getCode();
        String userInputs = codeUserPrompt.getUserInputs();

        publishAuditSnapshot(
                activityId,
                userid,
                "CODE_CHAT",
                "0",
                codeRequestDto.getUserInputs(),
                codeRequestDto.getCode(),
                null
        );

        String filterExpression = buildUserFilterExpression(userid);
        Flux<String> responseFlux = codingChatClient.prompt()
                .advisors(
                        new SafeGuardAdvisor(llmBlockedWords.FetchListWords()),
                        buildRagAdvisor()
                )
                .advisors(adv -> adv.param(
                        VectorStoreDocumentRetriever.FILTER_EXPRESSION, filterExpression))
                .system(sys -> sys.text(this.SystemDebugCode))
                .user(u -> u.text(this.userRequestCode)
                        .param("code", code)
                        .param("userInputs", userInputs))
                .stream().content();

        return trackStreamAudit(
                responseFlux,
                activityId,
                userid,
                "CODE_CHAT",
                credits,
                codeRequestDto.getUserInputs(),
                codeRequestDto.getCode()
        );
    }

    @Override
    public Flux<String> Chat_With_Model_Code(String input, String userid) {
        String activityId = UUID.randomUUID().toString();
        String credits = "0.1";

        String uinput = Chat_with_Prompt_Model(input, userid);

        publishAuditSnapshot(
                activityId,
                userid,
                "CHAT",
                "0",
                input,
                null,
                null
        );

        String filterExpression = buildUserFilterExpression(userid);
        Flux<String> responseFlux = codingChatClient.prompt()
                .advisors(
                        new SafeGuardAdvisor(llmBlockedWords.FetchListWords()),
                        buildRagAdvisor()
                )
                .advisors(adv -> adv.param(
                        VectorStoreDocumentRetriever.FILTER_EXPRESSION, filterExpression))
                .system(sys -> sys.text(this.SystemDebugCode))
                .user(u -> u.text(this.userRequestString)
                        .param("userInputs", uinput))
                .stream().content();

        return trackStreamAudit(
                responseFlux,
                activityId,
                userid,
                "CHAT",
                credits,
                input,
                null
        );
    }

    public void EventPublishers(String userid, String credits) {
        EventPublishers(userid, credits, UUID.randomUUID().toString());
    }

    public void EventPublishers(String userid, String credits, String activityId) {
        UserCredituseDTO userCredituseDTO = new UserCredituseDTO(userid, new BigDecimal(credits), activityId);
        tokenEventPublisher.publishTokenEvent(userCredituseDTO);
        TokenTransactionDTO tokenTransactionDTO = new TokenTransactionDTO();
        tokenTransactionDTO.setUserid(userid);
        tokenTransactionDTO.setAmount(new BigDecimal(credits));
        tokenTransactionDTO.setLocalDateTime(LocalDateTime.now());
        tokenTransactionDTO.setStatus("Debited");
        tokenLogsPublisher.TokenLogs(tokenTransactionDTO);
    }

    private RetrievalAugmentationAdvisor buildRagAdvisor() {
        return RetrievalAugmentationAdvisor.builder()
                .queryTransformers(
                        TranslationQueryTransformer.builder()
                                .chatClientBuilder(this.codingChatClient.mutate().clone())
                                .targetLanguage("english").build(),
                        RewriteQueryTransformer.builder()
                                .chatClientBuilder(this.codingChatClient.mutate().clone())
                                .build())
                .documentRetriever(VectorStoreDocumentRetriever.builder()
                        .similarityThreshold(0.5d).topK(4)
                        .vectorStore(this.vectorStore).build())
                .queryAugmenter(ContextualQueryAugmenter.builder()
                        .allowEmptyContext(true).build())
                .build();
    }

    private String buildUserFilterExpression(String userid) {
        String escaped = userid == null ? "" : userid.replace("\\", "\\\\").replace("'", "\\'");
        return "Userid == '" + escaped + "'";
    }

    private Flux<String> trackStreamAudit(
            Flux<String> stream,
            String activityId,
            String userId,
            String activityType,
            String credits,
            String userPrompt,
            String codeSnippet
    ) {
        StringBuilder responseBuffer = new StringBuilder();
        AtomicBoolean published = new AtomicBoolean(false);
        return stream
                .doOnNext(responseBuffer::append)
                .doFinally(signal -> {
                    if (published.compareAndSet(false, true)) {
                        String aiResponse = responseBuffer.toString();
                        boolean shouldBill = signal == SignalType.ON_COMPLETE
                                || (signal == SignalType.CANCEL && !aiResponse.isEmpty());
                        if (shouldBill) {
                            EventPublishers(userId, credits, activityId);
                        }
                        publishAuditSnapshot(
                                activityId,
                                userId,
                                activityType,
                                shouldBill ? credits : "0",
                                userPrompt,
                                codeSnippet,
                                aiResponse
                        );
                    }
                });
    }

    private void publishAuditSnapshot(
            String activityId,
            String userId,
            String activityType,
            String credits,
            String userPrompt,
            String codeSnippet,
            String aiResponse
    ) {
        UserAuditEventDTO auditEvent=UserAuditEventDTO.from(activityId,userId,activityType,
                new BigDecimal(credits),userPrompt,codeSnippet,aiResponse,buildChatHistoryJson(userId, aiResponse),LocalDateTime.now());
        auditEventPublisher.publishAuditEvent(auditEvent);
    }

    private String buildChatHistoryJson(String userId, String aiResponse) {
        List<Map<String, String>> entries = new ArrayList<>();
        try {
            List<Message> messages = chatMemory.get(userId);
            if (messages != null) {
                for (Message message : messages) {
                    Map<String, String> item = new LinkedHashMap<>();
                    item.put("role", message.getMessageType().name());
                    item.put("content", message.getText());
                    entries.add(item);
                }
            }
        } catch (Exception e) {
            log.warn("Unable to read chat memory for user {}: {}", userId, e.getMessage());
        }
        if (StringUtils.hasText(aiResponse)) {
            Map<String, String> assistantTurn = new LinkedHashMap<>();
            assistantTurn.put("role", "ASSISTANT_CODE_MENTOR");
            assistantTurn.put("content", aiResponse);
            entries.add(assistantTurn);
        }
        try {
            return objectMapper.writeValueAsString(entries);
        } catch (JacksonException e) {
            log.warn("Unable to serialize chat history for user {}: {}", userId, e.getMessage());
            return null;
        }
    }
}
