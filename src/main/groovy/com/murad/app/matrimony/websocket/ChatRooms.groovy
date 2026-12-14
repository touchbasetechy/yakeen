package com.murad.app.matrimony.websocket

import java.util.regex.Matcher
import java.util.regex.Pattern

/**
 * One-to-one rooms. A room id is "<lowerUserId>_<higherUserId>", so it is
 * deterministic and membership can be checked without a DB hit.
 */
class ChatRooms {

  private static final Pattern ROOM = Pattern.compile('^(\\d{1,18})_(\\d{1,18})$')

  static String roomIdFor(Long a, Long b) {
    "${Math.min(a, b)}_${Math.max(a, b)}".toString()
  }

  /** @return [lowId, highId] or null if the id is malformed  */
  static List<Long> participants(String roomId) {
    if (!roomId) return null
    Matcher m = ROOM.matcher(roomId)
    if (!m.matches()) return null
    Long a = Long.valueOf(m.group(1))
    Long b = Long.valueOf(m.group(2))
    a < b ? [a, b] : null
  }

  static boolean isParticipant(String roomId, Long userId) {
    userId != null && participants(roomId)?.contains(userId)
  }

  static Long otherParticipant(String roomId, Long userId) {
    List<Long> p = participants(roomId)
    p == null ? null : (p[0] == userId ? p[1] : p[0])
  }
}
