package com.peerprep;

import static org.assertj.core.api.Assertions.assertThat;

import com.peerprep.user.Difficulty;
import com.peerprep.user.ProgrammingLanguage;
import com.peerprep.user.Topic;
import com.peerprep.user.dto.PreferencesDto;
import com.peerprep.user.dto.UpdatePreferencesRequest;
import java.time.LocalTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

class UserPreferencesIT extends BaseIntegrationTest {

  private static final String PREFERENCES_URL = "/api/v1/users/me/preferences";

  private String registerAndGetToken() {
    return registerUser("prefs-" + UUID.randomUUID() + "@test.dev").getBody().accessToken();
  }

  @Test
  void putPreferences_firstTime_createsAndReturnsThem() {
    String token = registerAndGetToken();
    UpdatePreferencesRequest request =
        new UpdatePreferencesRequest(
            Topic.ALGORITHMS,
            Difficulty.MEDIUM,
            ProgrammingLanguage.JAVA,
            "America/New_York",
            LocalTime.of(18, 0),
            LocalTime.of(22, 0));

    ResponseEntity<PreferencesDto> putResponse =
        rest.exchange(
            PREFERENCES_URL,
            HttpMethod.PUT,
            new HttpEntity<>(request, bearer(token)),
            PreferencesDto.class);

    assertThat(putResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(putResponse.getBody().topic()).isEqualTo(Topic.ALGORITHMS);

    ResponseEntity<PreferencesDto> getResponse =
        rest.exchange(
            PREFERENCES_URL, HttpMethod.GET, new HttpEntity<>(bearer(token)), PreferencesDto.class);

    assertThat(getResponse.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(getResponse.getBody()).isEqualTo(putResponse.getBody());
  }

  @Test
  void getPreferences_neverSet_returns404() {
    String token = registerAndGetToken();

    ResponseEntity<String> response =
        rest.exchange(
            PREFERENCES_URL, HttpMethod.GET, new HttpEntity<>(bearer(token)), String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
  }

  @Test
  void putPreferences_invalidEnumValue_returns400() {
    String token = registerAndGetToken();
    String invalidJson =
        """
        {"topic":"ALGORITHMS","difficulty":"IMPOSSIBLE","language":"JAVA",
         "timezone":"America/New_York","windowStart":"18:00","windowEnd":"22:00"}""";

    ResponseEntity<String> response =
        rest.exchange(
            PREFERENCES_URL,
            HttpMethod.PUT,
            new HttpEntity<>(invalidJson, bearer(token)),
            String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void putPreferences_withoutAuth_returns401() {
    UpdatePreferencesRequest request =
        new UpdatePreferencesRequest(
            Topic.ALGORITHMS,
            Difficulty.MEDIUM,
            ProgrammingLanguage.JAVA,
            "America/New_York",
            LocalTime.of(18, 0),
            LocalTime.of(22, 0));

    ResponseEntity<String> response =
        rest.exchange(PREFERENCES_URL, HttpMethod.PUT, new HttpEntity<>(request), String.class);

    assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
  }
}
