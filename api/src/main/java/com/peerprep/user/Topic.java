package com.peerprep.user;

public enum Topic {
  ALGORITHMS(false),
  SYSTEM_DESIGN(true),
  BEHAVIORAL(true),
  SQL(true),
  FRONTEND(false);

  private final boolean languageAgnostic;

  Topic(boolean languageAgnostic) {
    this.languageAgnostic = languageAgnostic;
  }

  /**
   * Whether the programming language is irrelevant to pairing for this topic. Nobody writes Java
   * vs. Python in a behavioral or system-design round, so requiring a language match there only
   * fragments the queue.
   */
  public boolean isLanguageAgnostic() {
    return languageAgnostic;
  }
}
