package com.murad.app.matrimony

import com.murad.app.matrimony.identity.LoggedInIdentity
import com.murad.app.matrimony.websocket.ChatRooms
import grails.converters.JSON
import grails.plugin.springsecurity.annotation.Secured
import grails.plugin.springsecurity.userdetails.GrailsUser

/** REST side of chat: GET /chat/open/<otherUserId>?slot=<n>&before=<msgId>&max=50 */
@Secured('IS_AUTHENTICATED_FULLY')
class ChatController {

  def springSecurityService
  ChatService chatService

  def open(Long id) {
    Long me = currentUserId()

    if (me == null || id == null || !chatService.canChat(me, id) || !Person.exists(id)) {
      render status: 403, text: 'Forbidden'
      return
    }

    String roomId = ChatRooms.roomIdFor(me, id)
    List<ChatMessage> rows = chatService.history(roomId, params.long('before'), params.int('max', 50))

    render([roomId: roomId, messages: rows.collect { chatService.toMap(it) }] as JSON)
  }

  /**
   * Several accounts can be signed in at once (slots), but the HTTP session holds only one
   * Spring principal - the last login. So when ?slot= is present, resolve the person from
   * session.loggedInIdentities; a slot that is not in the session yields null (-> 403).
   * Without a slot, fall back to the principal.
   */
  private Long currentUserId() {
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
}
