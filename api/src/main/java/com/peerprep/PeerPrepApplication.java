package com.peerprep;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class PeerPrepApplication {

  public static void main(String[] args) {
    SpringApplication.run(PeerPrepApplication.class, args);
  }
}
