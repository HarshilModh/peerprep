package com.peerprep.user;

import com.peerprep.common.exception.ResourceNotFoundException;
import com.peerprep.user.dto.PreferencesDto;
import com.peerprep.user.dto.UpdatePreferencesRequest;
import com.peerprep.user.dto.UpdateProfileRequest;
import com.peerprep.user.dto.UserDto;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserService {

  private final UserRepository users;
  private final UserPreferencesRepository preferences;
  private final Clock clock;

  // [Spring] @Transactional works through a proxy: Spring wraps this bean, opens a DB
  // transaction before the method and commits/rolls back after it returns/throws. That's why
  // it only works on public methods called from *outside* the class (self-calls bypass the
  // proxy). readOnly=true skips dirty-checking and lets the driver optimize.
  @Transactional(readOnly = true)
  public UserDto getProfile(UUID userId) {
    return UserDto.from(getUser(userId));
  }

  @Transactional
  public UserDto updateProfile(UUID userId, UpdateProfileRequest request) {
    User user = getUser(userId);
    user.rename(request.displayName(), clock.instant());
    return UserDto.from(user);
  }

  @Transactional(readOnly = true)
  public PreferencesDto getPreferences(UUID userId) {
    return preferences
        .findById(userId)
        .map(PreferencesDto::from)
        .orElseThrow(() -> new ResourceNotFoundException("Preferences not set for this user"));
  }

  @Transactional
  public PreferencesDto upsertPreferences(UUID userId, UpdatePreferencesRequest request) {
    getUser(userId); // 404 if the user no longer exists
    UserPreferences prefs =
        preferences
            .findById(userId)
            .map(
                existing -> {
                  existing.update(
                      request.topic(),
                      request.difficulty(),
                      request.language(),
                      request.timezone(),
                      request.windowStart(),
                      request.windowEnd(),
                      clock.instant());
                  return existing;
                })
            .orElseGet(
                () ->
                    preferences.save(
                        new UserPreferences(
                            userId,
                            request.topic(),
                            request.difficulty(),
                            request.language(),
                            request.timezone(),
                            request.windowStart(),
                            request.windowEnd(),
                            clock.instant())));
    return PreferencesDto.from(prefs);
  }

  private User getUser(UUID userId) {
    return users
        .findById(userId)
        .orElseThrow(() -> new ResourceNotFoundException("User not found"));
  }
}
