package com.peerprep.ai;

/** Structured output target for the LLM (Spring AI BeanOutputConverter). */
public record SynthesizedFeedback(String summary, String actionItems) {}
