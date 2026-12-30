package io.github.akuthan.walletledger.adapters.web;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

/** Opaque pagination cursor: clients must not interpret it, only pass it back. */
final class Cursor {

  private Cursor() {}

  static String encode(long sequence) {
    return Base64.getUrlEncoder()
        .withoutPadding()
        .encodeToString(Long.toString(sequence).getBytes(StandardCharsets.UTF_8));
  }

  static Optional<Long> decode(String cursor) {
    if (cursor == null || cursor.isBlank()) {
      return Optional.empty();
    }
    try {
      String decoded = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
      return Optional.of(Long.parseLong(decoded));
    } catch (IllegalArgumentException e) {
      throw new InvalidCursorException();
    }
  }

  static final class InvalidCursorException extends RuntimeException {
    InvalidCursorException() {
      super("The cursor is not valid");
    }
  }
}
