package com.peerprep.user.dto;

public record UserStatsDto(
    long completedSessions, Double averageRatingReceived, long feedbackGiven) {}
