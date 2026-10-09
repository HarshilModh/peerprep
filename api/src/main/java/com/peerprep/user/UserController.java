package com.peerprep.user;

import com.peerprep.user.dto.PreferencesDto;
import com.peerprep.user.dto.UpdatePreferencesRequest;
import com.peerprep.user.dto.UpdateProfileRequest;
import com.peerprep.user.dto.UserDto;
import com.peerprep.user.dto.UserStatsDto;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

  private final UserService userService;
  private final UserStatsService userStatsService;

  @GetMapping("/me")
  public UserDto me(Authentication authentication) {
    return userService.getProfile(currentUserId(authentication));
  }

  @GetMapping("/me/stats")
  public UserStatsDto myStats(Authentication authentication) {
    return userStatsService.statsFor(currentUserId(authentication));
  }

  @PatchMapping("/me")
  public UserDto updateMe(
      Authentication authentication, @Valid @RequestBody UpdateProfileRequest request) {
    return userService.updateProfile(currentUserId(authentication), request);
  }

  @GetMapping("/me/preferences")
  public PreferencesDto myPreferences(Authentication authentication) {
    return userService.getPreferences(currentUserId(authentication));
  }

  @PutMapping("/me/preferences")
  public PreferencesDto updateMyPreferences(
      Authentication authentication, @Valid @RequestBody UpdatePreferencesRequest request) {
    return userService.upsertPreferences(currentUserId(authentication), request);
  }

  private UUID currentUserId(Authentication authentication) {
    // JwtAuthFilter sets the principal name to the user id from the token's subject claim.
    return UUID.fromString(authentication.getName());
  }
}
