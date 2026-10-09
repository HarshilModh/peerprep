package com.peerprep.interview;

import com.peerprep.interview.dto.QuestionDto;
import com.peerprep.user.Difficulty;
import com.peerprep.user.Topic;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/questions")
@RequiredArgsConstructor
public class QuestionController {

  private final QuestionService questionService;

  @GetMapping
  public List<QuestionDto> library(
      @RequestParam(required = false) Topic topic,
      @RequestParam(required = false) Difficulty difficulty) {
    return questionService.library(topic, difficulty);
  }
}
