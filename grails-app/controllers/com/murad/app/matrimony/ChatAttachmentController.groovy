package com.murad.app.matrimony

import com.murad.app.matrimony.identity.LoggedInIdentity
import com.murad.app.matrimony.websocket.ChatRooms
import grails.converters.JSON
import grails.gorm.transactions.Transactional
import grails.plugin.springsecurity.userdetails.GrailsUser
import org.springframework.web.multipart.MultipartFile

import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

class ChatAttachmentController {

  static allowedMethods = [upload: 'POST', download: 'GET']

  def springSecurityService
  ChatService chatService

  // Per-file limit comes from application.yml (chat.upload.maxBytes). Same value is handed to
  // chat.js through window.CHAT_CFG.maxBytes in the dashboard GSP.
  static final long DEFAULT_MAX_BYTES = 10L * 1024 * 1024

  // Allow-list: extension -> content type. The type stored/served always comes from here,
  // never from what the browser claims. SVG/HTML are intentionally absent.
  static final Map<String, String> TYPES = [
    png : 'image/png', jpg: 'image/jpeg', jpeg: 'image/jpeg', gif: 'image/gif', webp: 'image/webp',
    pdf : 'application/pdf',
    doc : 'application/msword',
    docx: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    xls : 'application/vnd.ms-excel',
    xlsx: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
    ppt : 'application/vnd.ms-powerpoint',
    pptx: 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
    txt : 'text/plain', csv: 'text/csv', zip: 'application/zip'
  ]

  // Only these are ever shown inline; everything else is forced to download.
  static final Set<String> INLINE_IMAGES = ['image/png', 'image/jpeg', 'image/gif', 'image/webp'] as Set

  // ── POST /chatAttachment/upload  (multipart: file, roomId) ─────────────
  @Transactional
  def upload() {
    Long me = currentPersonId()
    if (!me) return json(401, [error: 'Not signed in'])

    // room ids are strings like "118_215" (see /chat/open), not numbers
    String roomId = params.roomId?.toString()?.trim()
    if (!roomId || !isParticipant(roomId, me)) return json(403, [error: 'Not allowed in this chat'])

    MultipartFile f = request.getFile('file')
    if (!f || f.empty) return json(400, [error: 'No file received'])
    if (f.size > maxBytes()) return json(413, [error: 'File is too large'])

    String original = cleanName(f.originalFilename)
    String ext = original.contains('.') ? original.substring(original.lastIndexOf('.') + 1).toLowerCase() : ''
    String type = TYPES[ext]
    if (!type) return json(415, [error: 'This file type is not supported'])

    // images must really be images (check magic bytes, not just the extension)
    if (INLINE_IMAGES.contains(type)) {
      byte[] head = new byte[12]
      f.inputStream.withStream { it.read(head) }
      if (!matchesMagic(ext, head)) return json(415, [error: 'File content does not match its type'])
    }

    String stored = UUID.randomUUID().toString() + '.' + ext
    f.transferTo(uploadDir().resolve(stored).toFile())

    ChatAttachment att = new ChatAttachment(
      roomId: roomId, uploaderId: me, originalName: original,
      contentType: type, sizeBytes: f.size, storedName: stored)
    att.save(flush: true, failOnError: true)

    json(200, [attachmentId: att.id, name: att.originalName, contentType: att.contentType, size: att.sizeBytes])
  }

  // ── GET /chatAttachment/download/<id> ──────────────────────────────────
  def download(Long id) {
    Long me = currentPersonId()
    if (!me) return render(status: 401)

    ChatAttachment att = id ? ChatAttachment.get(id) : null
    // 404 (not 403) so ids of other rooms' files can't be probed
    if (!att || !isParticipant(att.roomId, me)) return render(status: 404)

    File file = uploadDir().resolve(att.storedName).toFile()
    if (!file.isFile()) return render(status: 404)

    boolean inline = INLINE_IMAGES.contains(att.contentType)
    String encodedName = URLEncoder.encode(att.originalName, 'UTF-8').replace('+', '%20')

    response.contentType = att.contentType
    response.setHeader('Content-Disposition', (inline ? 'inline' : 'attachment') + "; filename*=UTF-8''" + encodedName)
    response.setHeader('X-Content-Type-Options', 'nosniff')
    response.setHeader('Content-Security-Policy', "default-src 'none'; sandbox")
    response.setHeader('Cache-Control', 'private, max-age=3600')
    response.setContentLengthLong(file.length())
    file.withInputStream { response.outputStream << it }
    response.outputStream.flush()
    return null
  }

  // ── identity / authorisation (same slot logic as ChatController) ───────

  /** Signed-in person's id; honours ?slot=<n> via session.loggedInIdentities. */
  private Long currentPersonId() {
    Integer slot = params.int('slot')
    if (slot != null) {
      List<LoggedInIdentity> identities = session.loggedInIdentities as List<LoggedInIdentity>
      LoggedInIdentity identity = identities?.find { it.slot == slot }
      return identity?.personId as Long
    }

    def slotPerson = request.getAttribute('currentPerson')
    if (slotPerson instanceof Person) return ((Person) slotPerson).id

    def principal = springSecurityService.principal
    if (principal instanceof Person) return ((Person) principal).id
    if (principal instanceof GrailsUser) return ((GrailsUser) principal).id as Long
    (springSecurityService.currentUser instanceof Person) ? ((Person) springSecurityService.currentUser).id : null
  }

  /** True only if the room is exactly the room ChatRooms builds for (me, someone I may chat with). */
  private boolean isParticipant(String roomId, Long personId) {
    if (!roomId || personId == null) return false
    String[] parts = roomId.split('_')
    if (parts.length != 2 || !parts.every { it ==~ /\d+/ }) return false
    String otherStr = parts.find { it != personId.toString() }
    if (otherStr == null || !parts.contains(personId.toString())) return false
    Long other = otherStr as Long
    return ChatRooms.roomIdFor(personId, other) == roomId && chatService.canChat(personId, other)
  }

  // ── helpers ────────────────────────────────────────────────────────────
  /** Per-file limit in bytes: chat.upload.maxBytes from application.yml, else 10 MB. */
  private long maxBytes() {
    Long v = grailsApplication.config.getProperty('chat.upload.maxBytes', Long, DEFAULT_MAX_BYTES)
    return (v != null && v > 0) ? v : DEFAULT_MAX_BYTES
  }

  private Path uploadDir() {
    String dir = grailsApplication.config.getProperty('chat.upload.dir', String,
      System.getProperty('user.home') + '/chat-uploads')
    Path p = Paths.get(dir)
    Files.createDirectories(p)
    return p
  }

  private static String cleanName(String raw) {
    String n = (raw ?: 'file').replace('\\', '/')
    n = n.substring(n.lastIndexOf('/') + 1)                    // strip any path
    n = n.replaceAll(/[^\w.\- ()]/, '_').trim()                // keep it filename-safe
    if (n.length() > 120) {                                    // keep the extension when truncating
      int dot = n.lastIndexOf('.')
      String ext = (dot > 0 && n.length() - dot <= 10) ? n.substring(dot) : ''
      n = n.substring(0, 120 - ext.length()) + ext
    }
    return n ?: 'file'
  }

  private static boolean matchesMagic(String ext, byte[] h) {
    switch (ext) {
      case 'png':
        return (h[0] & 0xFF) == 0x89 && h[1] == 0x50 && h[2] == 0x4E && h[3] == 0x47
      case 'jpg':
      case 'jpeg':
        return (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF
      case 'gif':
        return h[0] == 0x47 && h[1] == 0x49 && h[2] == 0x46 && h[3] == 0x38
      case 'webp':   // "RIFF" .... "WEBP"
        return h[0] == 0x52 && h[1] == 0x49 && h[2] == 0x46 && h[3] == 0x46 &&
          h[8] == 0x57 && h[9] == 0x45 && h[10] == 0x42 && h[11] == 0x50
      default:
        return false
    }
  }

  private json(int status, Map body) {
    response.status = status
    render(contentType: 'application/json', text: (body as JSON).toString())
  }
}
