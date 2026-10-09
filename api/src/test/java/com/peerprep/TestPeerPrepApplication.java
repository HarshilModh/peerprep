package com.peerprep;

import org.springframework.boot.SpringApplication;

public class TestPeerPrepApplication {

  public static void main(String[] args) {
    SpringApplication.from(PeerPrepApplication::main)
        .with(TestcontainersConfiguration.class)
        .run(args);
  }
}
