package com.peerprep.ai;

import com.peerprep.feedback.SessionFeedback;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.converter.BeanOutputConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class OpenAiFeedbackSynthesizer implements FeedbackSynthesizer {

  private final ChatClient chatClient;
  private final String promptTemplate;

  public OpenAiFeedbackSynthesizer(
      ChatClient.Builder chatClientBuilder,
      @Value("classpath:prompts/feedback-synthesis.st") Resource promptResource) {
    this.chatClient = chatClientBuilder.build();
    try {
      this.promptTemplate = promptResource.getContentAsString(StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("Missing prompt template", e);
    }
  }

  @Override
  public SynthesizedFeedback synthesize(SessionFeedback first, SessionFeedback second) {
    // BeanOutputConverter appends a JSON-schema instruction ({format}) and parses the reply
    // back into the record — structured output per the CLAUDE.md AI section.
    BeanOutputConverter<SynthesizedFeedback> converter =
        new BeanOutputConverter<>(SynthesizedFeedback.class);
    var responseEntity =
        chatClient
            .prompt()
            .user(
                spec ->
                    spec.text(promptTemplate)
                        .param("feedbackA", render(first))
                        .param("feedbackB", render(second))
                        .param("format", converter.getFormat()))
            .call()
            .responseEntity(SynthesizedFeedback.class);
    logTokenUsage(responseEntity.response());
    return responseEntity.entity();
  }

  private String render(SessionFeedback feedback) {
    return "Rating: %d/5%nStrengths: %s%nImprovements: %s"
        .formatted(feedback.getRating(), feedback.getStrengths(), feedback.getImprovements());
  }

  private void logTokenUsage(ChatResponse response) {
    if (response != null && response.getMetadata() != null) {
      Usage usage = response.getMetadata().getUsage();
      if (usage != null) {
        log.info(
            "Feedback synthesis token usage: prompt={}, completion={}, total={}",
            usage.getPromptTokens(),
            usage.getCompletionTokens(),
            usage.getTotalTokens());
      }
    }
  }
}
