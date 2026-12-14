package com.murad.app.matrimony.chat

/** Retryable failure (DB down, deadlock...). Anything else goes straight to the DLQ. */
class TransientChatException extends RuntimeException {
  TransientChatException(String msg) { super(msg) }

  TransientChatException(String msg, Throwable cause) { super(msg, cause) }
}
