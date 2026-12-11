package com.murad.app.matrimony.card

import groovy.util.logging.Slf4j

/**
 * UserCardTagLib
 *
 * Renders a Bootstrap-based profile card (modeled on the existing person-card
 * markup) with an icon in place of a photo, fully curved corners, and a
 * semitransparent glassmorphic slide-in panel confined to the lower
 * (card-body) section — it never covers the icon area.
 *
 * The slide-in panel holds a row of square glass action buttons, declared as
 * nested <glass2:userCardButton> tags. If no buttons are declared, no panel is
 * rendered at all.
 *
 * Namespace : glass2
 * Tags      : glass2:userCard, glass2:userCardButton
 *
 * ── PANEL BEHAVIOR ────────────────────────────────────────────────────
 *  Open   : hover (real pointer devices only, via mouseenter), tapping/
 *           clicking the icon area, or keyboard focus entering the card.
 *  Close  : clicking/tapping anywhere outside the card, keyboard focus
 *           leaving the card, mouse leaving the card, or pressing Escape.
 *  The open panel swallows clicks: clicking/tapping the panel background
 *  (anywhere that is not a button) invokes NO controller/action — it does
 *  not follow the card's stretched-link either. Only the userCardButtons
 *  invoke controllers/actions. (While the panel is closed, the lower area
 *  still follows the card's stretched-link to the profile.)
 *
 * ── USAGE ──────────────────────────────────────────────────────────────
 *
 *  <glass2:userCard id="${person[0]}" firstName="${person[1]}" lastName="${person[2]}"
 *                    email="${person[3]}" gender="${person[4]}">
 *
 *    <!-- id defaults to the card's person id, sent as ?id=.. -->
 *    <glass2:userCardButton faIcon="message" tooltip="Send message"
 *                           controller="chat" action="open"/>
 *
 *    <!-- AJAX button: fetch() instead of navigation, result shown in a snackbar -->
 *    <glass2:userCardButton faIcon="heart" tooltip="Shortlist"
 *                           controller="shortlist" action="add" ajax="true"/>
 *
 *    <!-- ALTERNATING button: odd clicks (1,3,5..) -> shortlist/add,
 *         even clicks (2,4,6..) -> shortlist/remove -->
 *    <glass2:userCardButton faIcon="heart" tooltip="Shortlist / remove"
 *                           controller="shortlist" action="add"
 *                           altAction="remove" ajax="true"/>
 *
 *    <!-- ALTERNATING + ALREADY ACTIVE on page load (green, first click = remove) -->
 *    <glass2:userCardButton faIcon="heart" tooltip="Shortlist / remove"
 *                           controller="shortlist" action="add"
 *                           altAction="remove" ajax="true"
 *                           active="${person.shortlisted ? true : false}"/>
 *
 *    <!-- SHOW / REVOKE INTEREST: message modal on "show", custom active colour,
 *         tooltip swaps between the two states, both calls send ?receiverId=<card person id> -->
 *    <glass2:userCardButton faIcon="hand" tooltip="Show interest" altTooltip="Revoke interest"
 *                           controller="interest" action="sendAjax" altAction="withdrawAjax"
 *                           paramName="receiverId" ajax="true" doneColor="#ff2e7e"
 *                           messageModal="true" modalTitle="Show interest"
 *                           modalLabel="Add a message (optional)"
 *                           modalPlaceholder="Say hello and tell them why you are interested..."
 *                           modalSubmit="Show interest" modalParam="message" modalMaxLength="500"
 *                           active="${person.interested ? true : false}"/>
 *
 *    <!-- ALTERNATING with another controller and its own params -->
 *    <glass2:userCardButton faIcon="bell" tooltip="Follow / unfollow"
 *                           controller="follow" action="start" params="${[source: 'card']}"
 *                           altController="unfollow" altAction="stop"
 *                           altParams="${[source: 'card', reason: 'user']}" ajax="true"/>
 *
 *    <!-- extra params, custom param name, new tab -->
 *    <glass2:userCardButton icon="fa-regular fa-calendar" tooltip="Schedule meeting"
 *                           controller="meeting" action="create"
 *                           paramName="personId" params="${[source: 'card']}"
 *                           target="_blank"/>
 *  </glass2:userCard>
 *
 * ── LINK FORMAT (card link AND every button) ──────────────────────────
 *  The REQUEST ATTRIBUTE 'currentSlot' (request.getAttribute, NOT a request
 *  param) decides the URL shape:
 *    with a slot    : /u/{currentSlot}/{controller}/{action}?id={id}
 *    without a slot : /{controller}/{action}?id={id}
 *  The context path (if the app is deployed under one) is added automatically.
 *  The alternate (even-click) link uses exactly the same format.
 *
 * ── ALTERNATING CLICKS (altController / altAction / altParams) ────────
 *  A userCardButton that declares at least one of altController, altAction
 *  or altParams alternates between two targets, counting ITS OWN clicks
 *  from 1 on this page:
 *
 *    odd clicks  (1, 3, 5, ...) -> controller    / action    / params
 *    even clicks (2, 4, 6, ...) -> altController / altAction / altParams
 *
 *  Defaults:
 *    altController  not given -> the value of controller.
 *    altAction      not given -> the value of action when altController is
 *                   also not given (same endpoint, only the params differ);
 *                   otherwise omitted from the URL, like a blank action.
 *    altParams      not given -> no extra params (the person id param is
 *                   always added, exactly as for the primary link).
 *  A button that declares none of the three behaves as before (single target).
 *
 *  The counter lives in the browser, per button, and restarts at 1 whenever
 *  the page is loaded. It works for plain links (the href is switched just
 *  before the browser follows it, so target="_blank" etc. keep working) and
 *  for ajax="true" buttons (the fetch() call uses the link of that click).
 *  Clicks that are ignored (ajax button still busy) are not counted. An ajax
 *  call that FAILS also does not count: its click is rolled back so the next
 *  click retries the same target. A cancelled message modal does not count
 *  either.
 *
 * ── ACTIVE / "DONE" (GREEN) STATE ─────────────────────────────────────
 *  The CSS class glass2-user-card-btn--done makes a button green (or the
 *  colour given by doneColor). The colour is retained on hover, focus and press.
 *
 *  Initial state : active="true" renders the button in that state on page load.
 *                  On an alternating button the click counter is pre-set to
 *                  1, so the FIRST click goes to the alternate (undo) target.
 *  After an ajax click:
 *    - non-alternating button : done after any successful call.
 *    - alternating button     : done after a successful ODD click (the
 *                               primary / "activate" action), done removed
 *                               after a successful EVEN click (the alternate
 *                               / "undo" action).
 *    - failed call            : colour unchanged.
 *  SERVER OVERRIDE (alternating buttons): when the JSON body of ANY answer
 *  (success or failure) carries a boolean "active", the button follows it
 *  instead: active:true = done + next click is the alternate call,
 *  active:false = normal + next click is the primary call. This re-syncs a
 *  stale page (e.g. interest already revoked from another tab).
 *
 *  doneColor   Any CSS colour (e.g. '#ff2e7e', 'rgb(255,46,126)') used instead
 *              of green for the done state of THIS button, with a soft glow.
 *
 * ── TOOLTIP SWAP (altTooltip) ──────────────────────────────────────────
 *  On an alternating button, altTooltip is the tooltip of the even-click
 *  state. A button rendered with active="true" starts with altTooltip; after
 *  each successful (or server-synced) toggle the tooltip and the aria-label
 *  (unless ariaLabel was given) switch with the state.
 *
 * ── MESSAGE MODAL (messageModal="true", needs ajax="true") ────────────
 *  Clicking the button on its PRIMARY (odd) click opens ONE shared Bootstrap
 *  modal (built lazily, appended to <body>, Bootstrap 5 JS must be on the
 *  page) with a message textarea. The ajax call is made only when the modal's
 *  submit button is pressed, with the text sent as a form field (modalParam,
 *  default 'message'; omitted when empty). Cancel / close / Esc / backdrop
 *  makes NO call and does not count as a click. Even clicks (undo, e.g.
 *  revoke) go straight to the server with no modal. Ctrl/Cmd+Enter submits.
 *  If Bootstrap JS is missing, the call is made at once without a message.
 *
 * ── AJAX BUTTONS ──────────────────────────────────────────────────────
 *  Add ajax="true" to a userCardButton to call its URL with fetch() instead of
 *  navigating. The default HTTP method is POST (override with method="...").
 *  Requests carry "X-Requested-With: XMLHttpRequest" and "Accept: application/json".
 *
 *  The HTTP status of the response chooses the snackbar type; the "message"
 *  field of the JSON body (when present) is the text shown:
 *
 *    2xx                                  success  (green)
 *    400, 401, 405, 409, 422, 429         warning  (amber)
 *    anything else (403, 404, 5xx) and
 *    network failures                     error    (red)
 *
 *  A 2xx response whose JSON has success:false is shown as a warning. A
 *  redirected HTML answer (for example an expired session sent to a login
 *  page) is treated as 401. While a request is in flight the button is busy
 *  (aria-busy, ignores further clicks); after a success it gets the
 *  glass2-user-card-btn--done class (see ACTIVE / "DONE" STATE above).
 *  'target' is ignored for ajax buttons.
 *  The same HTTP method is used for both the primary and the alternate call.
 *
 *  The glass snackbar styles and script (glass:snackbarStyles) are emitted
 *  automatically, once per page, whenever a card has an ajax button. Having
 *  <glass:snackbarStyles/> in the layout as well is harmless: the script is
 *  guarded, only the stylesheet is repeated.
 *
 * ── TOOLTIPS ──────────────────────────────────────────────────────────
 *  Button tooltips reuse the shared glass tooltip design tokens and the
 *  .glass-tooltip-portal bubble from glass:tooltipStyles (emitted
 *  automatically, once per page). One bubble is appended to <body> and
 *  positioned by JS, so the card's overflow:hidden never clips it.
 *    Mouse    : hover
 *    Keyboard : focus-visible
 *    Touch    : long-press (~0.45s) shows it without navigating
 *
 * ── STAGGER EFFECT ────────────────────────────────────────────────────
 *  Each card fades and slides up on page load, delayed by its position among
 *  the userCard tags rendered in the current request (card 0 = no delay,
 *  card 1 = 1 x staggerDelay, ...). The step is capped at MAX_STAGGER_STEPS
 *  so long lists don't leave the last cards waiting several seconds.
 *  Disabled automatically for users who prefer reduced motion.
 *
 * ── userCard ATTRIBUTES ───────────────────────────────────────────────
 *  id          REQUIRED - person id, passed as the 'id' query param of the link
 *  firstName   REQUIRED
 *  lastName    REQUIRED
 *  email       REQUIRED
 *  gender      Used for the default icon (Male/Female) and shown as text
 *  icon        Full icon class string (e.g. 'fa-solid fa-user') - overrides the gender default
 *  faIcon      FontAwesome icon name without prefix (e.g. 'user') - alternative to icon
 *  faStyle     FontAwesome style prefix: fas, far, fab, fal, fad (default: 'fas') - used with faIcon
 *  controller  Card link controller (default: 'spouseprofile')
 *  action      Card link action (default: 'readSpouseProfile')
 *  paramName   Name of the id query param passed to the card link (default: 'id')
 *  width       Card width, any CSS width value (default: '18rem')
 *  margin      Outer margin around the card, any CSS margin value (default: '0.75rem')
 *  stagger     Enable the staggered fade/slide-in entrance (default: true; pass false to disable)
 *  staggerDelay  Delay added per card, any CSS time value (default: '80ms')
 *
 * ── userCardButton ATTRIBUTES (must be nested inside userCard) ────────
 *  controller  REQUIRED - link controller (used for odd clicks)
 *  action      Link action (omitted from the URL when blank) (odd clicks)
 *  params      Map of extra query params (odd clicks)
 *  altController  Controller for even clicks (default: the value of controller)
 *  altAction   Action for even clicks (see ALTERNATING CLICKS for the default)
 *  altParams   Map of extra query params for even clicks
 *  active      true = the button is rendered in the "done" state on page
 *              load (e.g. already shortlisted). On alternating buttons the click
 *              counter starts at 1, so the first click is the alternate (undo)
 *              call. (default: false)
 *  doneColor   CSS colour of the done state for this button (default: green)
 *  tooltip     Tooltip text; also used as the aria-label unless ariaLabel is given
 *  altTooltip  Tooltip of the even-click / active state (alternating buttons)
 *  ariaLabel   Accessible name (defaults to the current tooltip)
 *  icon        Full icon class string (e.g. 'fa-regular fa-heart')
 *  faIcon      FontAwesome icon name without prefix (e.g. 'heart')
 *  faStyle     FontAwesome style prefix (default: 'fas') - used with faIcon
 *  id          Person id override (default: the enclosing card's id)
 *  paramName   Name of the id query param (default: 'id') - used by BOTH targets
 *  target      Link target, e.g. '_blank' (rel="noopener noreferrer" is added); ignored when ajax="true"
 *  class       Extra CSS classes for the button
 *  ajax        true  = BOTH the controller/action call (odd clicks) and the
 *                      altController/altAction call (even clicks) are made with
 *                      fetch() and reported in a snackbar.
 *              false = BOTH are normal navigations (href followed, 'target' honored).
 *              (default: false). One flag governs both targets.
 *  method      HTTP method for ajax buttons: GET, POST, PUT, PATCH or DELETE (default: 'POST')
 *  messageModal  true = primary clicks open the message modal first (needs ajax="true")
 *  modalTitle    Modal heading (default: the tooltip, else 'Add a message')
 *  modalLabel    Label above the textarea (default: 'Message (optional)')
 *  modalPlaceholder  Textarea placeholder
 *  modalSubmit   Text of the modal's submit button (default: 'Send')
 *  modalParam    Name of the form field carrying the text (default: 'message')
 *  modalMaxLength  Max characters, 1-2000 (default: 500)
 */
@Slf4j
class UserCardTagLib {

  static namespace = 'glass2'

  private static final String STYLE_SENTINEL = 'glass2UserCardStyleInjected'
  private static final String SCRIPT_SENTINEL = 'glass2UserCardScriptInjected'
  private static final String BUTTON_STYLE_SENTINEL = 'glass2UserCardButtonStyleInjected'
  private static final String BUTTON_SCRIPT_SENTINEL = 'glass2UserCardButtonScriptInjected'
  private static final String AJAX_STYLE_SENTINEL = 'glass2UserCardAjaxStyleInjected'
  private static final String AJAX_SCRIPT_SENTINEL = 'glass2UserCardAjaxScriptInjected'
  private static final String ALT_SCRIPT_SENTINEL = 'glass2UserCardAltScriptInjected'
  private static final String MODAL_STYLE_SENTINEL = 'glass2UserCardModalStyleInjected'
  private static final String MODAL_SCRIPT_SENTINEL = 'glass2UserCardModalScriptInjected'
  private static final String SNACKBAR_SENTINEL = 'glass2UserCardSnackbarInjected'
  private static final String INDEX_ATTRIBUTE = 'glass2UserCardIndex'
  private static final String CARD_CONTEXT_ATTRIBUTE = 'glass2UserCardContext'
  private static final String SLOT_ATTRIBUTE = 'currentSlot'
  private static final int MAX_STAGGER_STEPS = 12
  private static final int DEFAULT_MODAL_MAX_LENGTH = 500
  private static final List<String> AJAX_METHODS = ['GET', 'POST', 'PUT', 'PATCH', 'DELETE']

  def userCard = { attrs, body ->

    def personId = attrs.id
    def firstName = attrs.firstName ?: ''
    def lastName = attrs.lastName ?: ''
    def email = attrs.email ?: ''
    def gender = attrs.gender ?: ''
    def controller = attrs.controller ?: 'spouseprofile'
    def action = attrs.action ?: 'readSpouseProfile'
    def paramName = attrs.paramName ?: 'id'
    def width = attrs.width ?: '18rem'
    def margin = attrs.margin ?: '0.75rem'
    def stagger = attrs.stagger == null ? true : attrs.stagger.toString().toBoolean()
    def staggerDelay = attrs.staggerDelay ?: '80ms'

    // Position of this card among the userCard tags rendered in this request
    int cardIndex = (request.getAttribute(INDEX_ATTRIBUTE) ?: 0) as int
    request.setAttribute(INDEX_ATTRIBUTE, cardIndex + 1)
    int staggerStep = Math.min(cardIndex, MAX_STAGGER_STEPS)

    def icon = owner.resolveIcon(attrs, gender)

    // Render nested userCardButton tags. The context lets each button inherit
    // the card's person id and keeps track of its own position (for the
    // staggered reveal inside the panel).
    request.setAttribute(CARD_CONTEXT_ATTRIBUTE, [id: personId, index: 0])
    String buttonsHtml
    try {
      buttonsHtml = body()?.toString()?.trim() ?: ''
    } finally {
      request.removeAttribute(CARD_CONTEXT_ATTRIBUTE)
    }
    // The panel is created automatically whenever at least one button rendered.
    boolean hasButtons = buttonsHtml.contains('glass2-user-card-btn')
    if (buttonsHtml && !hasButtons) {
      log.warn('glass2:userCard body had content but no valid glass2:userCardButton output - panel not rendered')
      out << '<!-- glass2:userCard: body contained no valid glass2:userCardButton, so no slide-in panel was rendered -->'
    }

    emitAssets()
    if (hasButtons) emitButtonAssets()
    // fetch() handler + snackbar assets, only when at least one button is ajax="true"
    if (hasButtons && buttonsHtml.contains('data-gt-ajax')) emitAjaxAssets()
    // odd/even click alternation, only when at least one button declares alt* attributes
    if (hasButtons && buttonsHtml.contains('data-gt-href-even')) emitAltScript()
    // Bootstrap message modal, only when at least one button declares messageModal="true"
    if (hasButtons && buttonsHtml.contains('data-gt-modal="true"')) emitModalAssets()

    def href = owner.buildHref(controller.toString(), action.toString(), [(paramName): personId])

    String panelHtml = hasButtons ? """
    <div class="glass2-user-card-panel" data-gt-panel>
      <div class="glass2-user-card-actions" role="group" aria-label="Profile actions">
        ${buttonsHtml}
      </div>
    </div>""" : ''

    out << """
<div class="glass2-user-card${stagger ? ' glass2-user-card-stagger' : ''}" tabindex="0"
     style="width: ${width}; margin: ${margin}; --gt-stagger-index: ${staggerStep}; --gt-stagger-delay: ${staggerDelay};">
  <div class="glass2-user-card-icon-wrap" data-gt-trigger>
    <i class="${icon}"></i>
  </div>
  <div class="glass2-user-card-lower">
    <div class="card-body">
      <h5 class="card-title">${firstName}&nbsp;${lastName}</h5>
      <div class="glass2-user-card-meta">
        <span class="glass2-user-card-meta-row">
          <i class="fa-solid fa-venus-mars"></i>
          <span class="glass2-user-card-meta-text">${gender}</span>
        </span>
        <span class="glass2-user-card-meta-row">
          <i class="fa-solid fa-envelope"></i>
          <span class="glass2-user-card-meta-text">${email}</span>
        </span>
      </div>
      <a href="${href}" class="stretched-link"></a>
    </div>${panelHtml}
  </div>
</div>
"""
  }

  /**
   * glass2:userCardButton — one square glass action button inside the card's
   * slide-in panel. Must be nested inside glass2:userCard.
   */
  def userCardButton = { attrs, body ->

    Map ctx = request.getAttribute(CARD_CONTEXT_ATTRIBUTE) as Map
    if (ctx == null) {
      log.warn('glass2:userCardButton must be nested inside glass2:userCard - skipped')
      out << '<!-- glass2:userCardButton skipped: it must be nested INSIDE the glass2:userCard tag body -->'
      return
    }

    String controllerName = attrs.controller?.toString()?.trim()
    if (!controllerName) {
      log.warn('glass2:userCardButton requires a controller attribute - skipped')
      out << '<!-- glass2:userCardButton skipped: missing required controller attribute -->'
      return
    }
    String actionName = attrs.action?.toString()?.trim()
    String paramName = (attrs.paramName ?: 'id').toString()
    def personId = attrs.id != null ? attrs.id : ctx.id

    Map linkParams = [:]
    if (attrs.params instanceof Map) linkParams.putAll(attrs.params as Map)
    if (personId != null && personId.toString() != '') linkParams[paramName] = personId

    // ── Alternate target (even clicks) ────────────────────────────────────
    // Alternation is switched on only when at least one alt* attribute is given.
    String altController = attrs.altController?.toString()?.trim()
    String altAction = attrs.altAction?.toString()?.trim()
    boolean hasAlt = altController || altAction || (attrs.altParams instanceof Map && ((Map) attrs.altParams))
    if (!altController) {
      altController = controllerName                 // default: same controller
      if (!altAction) altAction = actionName         // same endpoint, only altParams differ
    }
    Map altLinkParams = [:]
    if (attrs.altParams instanceof Map) altLinkParams.putAll(attrs.altParams as Map)
    if (personId != null && personId.toString() != '') altLinkParams[paramName] = personId

    int buttonIndex = (ctx.index ?: 0) as int
    ctx.index = buttonIndex + 1

    String href = owner.buildHref(controllerName, actionName, linkParams).encodeAsHTML()
    String iconClass = owner.resolveButtonIcon(attrs)

    // active="true" = already in the "done" state on page load, e.g. already
    // shortlisted. For alternating buttons the click counter starts at 1, so the
    // first click goes to the alternate (undo) target.
    boolean active = attrs.active != null && attrs.active.toString().trim().toBoolean()
    String activeClass = active ? ' glass2-user-card-btn--done' : ''
    String clicksAttr = (active && hasAlt) ? ' data-gt-clicks="1"' : ''

    // Tooltip: with altTooltip on an alternating button, the tooltip follows the state
    // (active = alternate text). The JS swaps data-gt-tooltip after each toggle.
    String tooltip = attrs.tooltip?.toString()?.trim() ?: ''
    String altTooltip = attrs.altTooltip?.toString()?.trim() ?: ''
    boolean swapTooltip = hasAlt && tooltip && altTooltip
    String shownTooltip = (swapTooltip && active) ? altTooltip : tooltip
    boolean explicitAria = attrs.ariaLabel != null && attrs.ariaLabel.toString().trim() != ''
    String ariaLabel = (explicitAria ? attrs.ariaLabel : shownTooltip)?.toString()?.trim() ?: ''
    String extraClass = attrs['class'] ? " ${attrs['class'].toString().encodeAsHTML()}" : ''

    // The alt script (emitAltScript) counts this button's clicks and, just
    // before the browser/fetch uses the href, sets it to the odd or even link.
    String altAttrs = ''
    if (hasAlt) {
      String altHref = owner.buildHref(altController, altAction, altLinkParams).encodeAsHTML()
      altAttrs = " data-gt-href-odd=\"${href}\" data-gt-href-even=\"${altHref}\""
    }

    // AJAX mode: the delegated fetch() handler (emitAjaxScript) picks these
    // attributes up; the href stays on the <a> as the request URL.
    boolean ajax = attrs.ajax != null && attrs.ajax.toString().trim().toBoolean()
    String method = (attrs.method ?: 'POST').toString().trim().toUpperCase()
    if (!AJAX_METHODS.contains(method)) method = 'POST'
    String ajaxAttrs = ajax ? " data-gt-ajax=\"true\" data-gt-method=\"${method}\"" : ''

    // Message modal (primary clicks only; meaningful for ajax buttons only)
    boolean modal = ajax && attrs.messageModal != null && attrs.messageModal.toString().trim().toBoolean()
    String modalAttrs = ''
    if (modal) {
      String modalTitle = (attrs.modalTitle ?: tooltip ?: 'Add a message').toString().trim()
      String modalLabel = (attrs.modalLabel ?: 'Message (optional)').toString().trim()
      String modalPlaceholder = (attrs.modalPlaceholder ?: '').toString().trim()
      String modalSubmit = (attrs.modalSubmit ?: 'Send').toString().trim()
      String modalParam = (attrs.modalParam ?: 'message').toString().trim()
      String maxText = attrs.modalMaxLength?.toString()?.trim()
      int modalMax = (maxText && maxText.isInteger()) ? maxText.toInteger() : DEFAULT_MODAL_MAX_LENGTH
      modalMax = Math.max(1, Math.min(modalMax, 2000))
      modalAttrs = " data-gt-modal=\"true\" data-gt-modal-title=\"${modalTitle.encodeAsHTML()}\"" +
        " data-gt-modal-label=\"${modalLabel.encodeAsHTML()}\"" +
        " data-gt-modal-placeholder=\"${modalPlaceholder.encodeAsHTML()}\"" +
        " data-gt-modal-submit=\"${modalSubmit.encodeAsHTML()}\"" +
        " data-gt-modal-param=\"${modalParam.encodeAsHTML()}\"" +
        " data-gt-modal-max=\"${modalMax}\""
    }

    // target is meaningless for a fetch() call, so it is dropped for ajax buttons
    String targetAttrs = (attrs.target && !ajax)
      ? " target=\"${attrs.target.toString().encodeAsHTML()}\" rel=\"noopener noreferrer\""
      : ''
    String tooltipAttr = shownTooltip ? " data-gt-tooltip=\"${shownTooltip.encodeAsHTML()}\"" : ''
    if (swapTooltip) {
      tooltipAttr += " data-gt-tooltip-odd=\"${tooltip.encodeAsHTML()}\" data-gt-tooltip-even=\"${altTooltip.encodeAsHTML()}\""
      if (!explicitAria) tooltipAttr += ' data-gt-aria-sync="true"'
    }
    String ariaAttr = ariaLabel ? " aria-label=\"${ariaLabel.encodeAsHTML()}\"" : ''

    // doneColor: a CSS colour for this button's done state (plain colour tokens only)
    String doneColor = attrs.doneColor?.toString()?.trim()
    if (doneColor && !(doneColor ==~ /^[#A-Za-z0-9(),.%\s-]{1,40}$/)) {
      log.warn("glass2:userCardButton ignored an unsafe doneColor value: ${doneColor}")
      doneColor = null
    }
    String doneStyle = doneColor ? " --gt-done-color: ${doneColor};" : ''

    out << """<a href="${href}" class="glass2-user-card-btn${extraClass}${activeClass}"${tooltipAttr}${ariaAttr}${targetAttrs}${ajaxAttrs}${altAttrs}${modalAttrs}${clicksAttr} style="--gt-btn-index: ${buttonIndex};${doneStyle}"><i class="${iconClass}" aria-hidden="true"></i></a>"""
  }

  /**
   * Resolves the icon class string, honoring explicit icon/faIcon overrides
   * first, then falling back to a gender-based default. Must NOT be private
   * — called via owner. from the tag closure.
   */
  def resolveIcon(attrs, gender) {
    if (attrs.icon) return attrs.icon
    if (attrs.faIcon) {
      def faStyle = attrs.faStyle ?: 'fas'
      return "${faStyle} fa-${attrs.faIcon}"
    }
    switch (gender?.toString()?.toLowerCase()) {
      case 'female': return 'fa-solid fa-person-dress'
      case 'male': return 'fa-solid fa-person'
      default: return 'fa-solid fa-user'
    }
  }

  /**
   * Resolves a button's icon class string: icon, then faIcon (+faStyle),
   * then a neutral default. Must NOT be private — called via owner.
   */
  String resolveButtonIcon(attrs) {
    if (attrs.icon) return attrs.icon.toString().encodeAsHTML()
    if (attrs.faIcon) {
      def faStyle = attrs.faStyle ?: 'fas'
      return "${faStyle} fa-${attrs.faIcon}".toString().encodeAsHTML()
    }
    return 'fa-solid fa-arrow-right'
  }

  /**
   * Builds the link for the card and for every button. A 'currentSlot'
   * REQUEST ATTRIBUTE switches the shape from /{controller}/{action} to
   * /u/{slot}/{controller}/{action}. Must NOT be private — called via owner.
   */
  String buildHref(String controllerName, String actionName, Map linkParams) {
    def currentSlot = request.getAttribute(SLOT_ATTRIBUTE)?.toString()?.trim()
    def pathPrefix = currentSlot ? "/u/${encodeSegment(currentSlot)}" : ''
    def path = "${pathPrefix}/${controllerName}" + (actionName ? "/${actionName}" : '')
    return g.createLink(uri: path.toString(), params: linkParams).toString()
  }

  /**
   * Percent-encodes a single URL path segment (spaces as %20, not '+').
   * Must NOT be private — called via owner. from the tag closure.
   */
  String encodeSegment(String value) {
    return URLEncoder.encode(value, 'UTF-8').replace('+', '%20')
  }

  private void emitAssets() {
    emitStyle()
    emitScript()
  }

  /** Shared tooltip tokens/portal CSS + button CSS + tooltip JS (each once per request). */
  private void emitButtonAssets() {
    out << glass.tooltipStyles()
    emitButtonStyle()
    emitButtonScript()
  }

  /** Snackbar styles/script + ajax button CSS + fetch() handler (each once per request). */
  private void emitAjaxAssets() {
    if (!request.getAttribute(SNACKBAR_SENTINEL)) {
      request.setAttribute(SNACKBAR_SENTINEL, true)
      out << glass.snackbarStyles()
    }
    emitAjaxStyle()
    emitAjaxScript()
  }

  /** Message modal CSS + JS (each once per request). */
  private void emitModalAssets() {
    emitModalStyle()
    emitModalScript()
  }

  private void emitStyle() {
    if (request.getAttribute(STYLE_SENTINEL)) return
    request.setAttribute(STYLE_SENTINEL, true)
    out << '''
<link rel="preconnect" href="https://fonts.googleapis.com"/>
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin/>
<link href="https://fonts.googleapis.com/css2?family=Inter:wght@400;500;600;700&display=swap" rel="stylesheet"/>
<style id="glass2-user-card-styles">
.glass2-user-card {
  position: relative;
  display: flex;
  flex-direction: column;
  border: none;
  border-radius: 20px;
  overflow: hidden;
  background: #ffffff;
  box-shadow: 0 4px 18px rgba(0,0,0,0.10);
  outline: none;
  font-family: 'Inter', -apple-system, 'Segoe UI', Roboto, sans-serif;
  transition: transform 0.25s cubic-bezier(0.4,0,0.2,1), box-shadow 0.25s cubic-bezier(0.4,0,0.2,1);
}
.glass2-user-card:focus-visible {
  outline: 2px solid #6a5cff;
  outline-offset: 3px;
}
.glass2-user-card.gt-panel-open {
  box-shadow: 0 10px 28px rgba(0,0,0,0.16);
}

/* ── Staggered entrance ────────────────────────────────────────────────
   Per-card delay = index x delay-step, supplied as inline CSS variables.
   fill-mode 'backwards' keeps the card hidden during its delay but leaves
   no transform behind afterwards, so hover/other transforms still work. */
.glass2-user-card-stagger {
  animation: glass2-card-in 0.55s cubic-bezier(0.22, 1, 0.36, 1) backwards;
  animation-delay: calc(var(--gt-stagger-index, 0) * var(--gt-stagger-delay, 80ms));
}
@keyframes glass2-card-in {
  from { opacity: 0; transform: translateY(24px) scale(0.96); }
  to   { opacity: 1; transform: translateY(0) scale(1); }
}

/* ── Icon area — the panel never covers this ─────────────────────────── */
.glass2-user-card-icon-wrap {
  display: flex;
  align-items: center;
  justify-content: center;
  width: 100%;
  aspect-ratio: 16 / 10;
  background: linear-gradient(135deg, #6a5cff 0%, #b06ab3 100%);
  cursor: pointer;
  -webkit-tap-highlight-color: transparent;
}
.glass2-user-card-icon-wrap i {
  font-size: 4rem;
  color: rgba(255,255,255,0.95);
}

/* ── Lower section — positioning context for the panel ────────────────
   The panel is `inset:0` *relative to this element*, not the whole card,
   so it can only ever slide up as far as this element's top edge — i.e.
   exactly the bottom of the icon-wrap above it.                        */
.glass2-user-card-lower {
  position: relative;
  flex: 1;
  display: flex;
  flex-direction: column;
}
.glass2-user-card .card-body {
  padding: 1.1rem 1.2rem 1.25rem;
}
.glass2-user-card .card-title {
  margin: 0 0 0.65rem;
  font-size: 1.08rem;
  font-weight: 700;
  letter-spacing: -0.01em;
  line-height: 1.3;
  color: #1a1a2e;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
}
.glass2-user-card-meta {
  display: flex;
  flex-direction: column;
  gap: 0.4rem;
  padding-top: 0.6rem;
  border-top: 1px solid rgba(0,0,0,0.07);
}
.glass2-user-card-meta-row {
  display: flex;
  align-items: center;
  gap: 0.55rem;
  min-width: 0;
}
.glass2-user-card-meta-row i {
  flex-shrink: 0;
  width: 1.1rem;
  text-align: center;
  font-size: 0.8rem;
  color: #6a5cff;
}
.glass2-user-card-meta-text {
  font-size: 0.86rem;
  font-weight: 500;
  color: #5b5f73;
  line-height: 1.4;
  white-space: nowrap;
  overflow: hidden;
  text-overflow: ellipsis;
  min-width: 0;
}

/* ── Slide-in semitransparent glass panel ─────────────────────────────
   Closed by default. Opened only by the JS-managed .gt-panel-open class
   (see glass2-user-card-script below) — hover, focus, click/tap and
   Escape are all normalized through that single class so open/close is
   deterministic and identical across mouse, keyboard, and touch.

   While CLOSED the panel is pointer-events:none (and visibility:hidden),
   so the card's stretched-link underneath keeps working.
   While OPEN the panel captures the pointer (pointer-events:auto): a click
   on its background hits the panel, NOT the stretched-link, so it invokes
   no controller/action. Only the buttons inside it are links/actions.
   visibility:hidden while closed keeps the buttons out of the tab order
   and the accessibility tree until the panel is shown.                  */
.glass2-user-card-panel {
  position: absolute;
  top: 0; right: 0; bottom: 0; left: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  padding: 0.75rem;
  box-sizing: border-box;
  background: rgba(20, 16, 40, 0.42);
  -webkit-backdrop-filter: blur(10px) saturate(150%);
          backdrop-filter: blur(10px) saturate(150%);
  opacity: 0;
  visibility: hidden;
  -webkit-transform: translateY(100%);
          transform: translateY(100%);
  transition: transform 0.32s cubic-bezier(0.4,0,0.2,1),
              opacity 0.32s ease,
              visibility 0s linear 0.32s;
  pointer-events: none;
  cursor: default;
  z-index: 2;
}
.glass2-user-card.gt-panel-open .glass2-user-card-panel {
  opacity: 1;
  visibility: visible;
  pointer-events: auto;
  -webkit-transform: translateY(0);
          transform: translateY(0);
  transition: transform 0.32s cubic-bezier(0.4,0,0.2,1),
              opacity 0.32s ease,
              visibility 0s linear 0s;
}
.glass2-user-card-actions {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  justify-content: center;
  gap: 0.65rem;
  max-width: 100%;
}

/* ── Backdrop-filter fallback for browsers without support ───────────── */
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .glass2-user-card-panel {
    background: rgba(20, 16, 40, 0.72);
  }
}

/* ── Reduced motion ────────────────────────────────────────────────────*/
@media (prefers-reduced-motion: reduce) {
  .glass2-user-card,
  .glass2-user-card-panel {
    transition: none !important;
  }
  .glass2-user-card-stagger {
    animation: none !important;
  }
}
</style>
'''
  }

  private void emitButtonStyle() {
    if (request.getAttribute(BUTTON_STYLE_SENTINEL)) return
    request.setAttribute(BUTTON_STYLE_SENTINEL, true)
    out << '''
<style id="glass2-user-card-button-styles">
/* ── Square glass action button ───────────────────────────────────────
   44px default = the recommended minimum touch target. Tune per page with
   --gt-btn-size / --gt-btn-radius (set --gt-btn-radius: 0 for hard corners).
   Note: a nested backdrop-filter can only blur what is inside the panel's
   own backdrop root, so the glass look here comes mostly from the tint,
   the hairline border and the inset highlight — which is intentional and
   renders consistently in Chrome, Safari and Firefox.                    */
.glass2-user-card-btn {
  --gt-btn-size: 2.75rem;
  --gt-btn-radius: 12px;
  position: relative;
  display: inline-flex;
  align-items: center;
  justify-content: center;
  flex: 0 0 auto;
  box-sizing: border-box;
  width: var(--gt-btn-size);
  height: var(--gt-btn-size);
  border-radius: var(--gt-btn-radius);
  color: #ffffff;
  font-size: 1.05rem;
  line-height: 1;
  text-decoration: none;
  cursor: pointer;
  background: rgba(255,255,255,0.26);
  border: 1px solid rgba(255,255,255,0.38);
  box-shadow: 0 4px 14px rgba(0,0,0,0.22),
              inset 0 1px 0 rgba(255,255,255,0.38);
  -webkit-backdrop-filter: blur(8px) saturate(160%);
          backdrop-filter: blur(8px) saturate(160%);

  /* Hidden + inert until the panel opens (re-enabled below when open). */
  pointer-events: none;
  opacity: 0;
  -webkit-transform: translateY(10px) scale(0.9);
          transform: translateY(10px) scale(0.9);
  transition: opacity 0.22s ease,
              transform 0.22s cubic-bezier(0.22, 1, 0.36, 1),
              background-color 0.18s ease,
              border-color 0.18s ease,
              box-shadow 0.18s ease;

  /* Touch ergonomics */
  -webkit-tap-highlight-color: transparent;
  -webkit-touch-callout: none;
  -webkit-user-select: none;
     -moz-user-select: none;
      -ms-user-select: none;
          user-select: none;
  touch-action: manipulation;
}
.glass2-user-card-btn i {
  pointer-events: none;
}
.glass2-user-card.gt-panel-open .glass2-user-card-btn {
  pointer-events: auto;
  opacity: 1;
  -webkit-transform: none;
          transform: none;
  /* Staggered reveal: --gt-btn-index is set inline per button */
  transition-delay: calc(60ms + var(--gt-btn-index, 0) * 45ms);
}
@media (hover: hover) and (pointer: fine) {
  .glass2-user-card.gt-panel-open .glass2-user-card-btn:hover {
    background: rgba(255,255,255,0.38);
    border-color: rgba(255,255,255,0.6);
    box-shadow: 0 8px 20px rgba(0,0,0,0.28),
                inset 0 1px 0 rgba(255,255,255,0.5);
    -webkit-transform: translateY(-2px);
            transform: translateY(-2px);
    transition-delay: 0s;
  }
}
.glass2-user-card.gt-panel-open .glass2-user-card-btn:active {
  background: rgba(255,255,255,0.32);
  -webkit-transform: scale(0.94);
          transform: scale(0.94);
  transition-delay: 0s;
  transition-duration: 0.08s;
}
.glass2-user-card-btn:focus {
  outline: 2px solid #ffffff;
  outline-offset: 2px;
}
.glass2-user-card-btn:focus:not(:focus-visible) {
  outline: none;
}

/* Solid-ish fallback when backdrop-filter is unsupported */
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .glass2-user-card-btn {
    background: rgba(255,255,255,0.32);
  }
}

/* Visible state for the shared tooltip bubble (glass:tooltipStyles owns the
   base .glass-tooltip-portal rules: tokens, blur, fallback, nowrap). */
.glass-tooltip-portal.glass2-tt-visible {
  opacity: 1;
  -webkit-transform: scale(1);
          transform: scale(1);
}

/* ── Active / "done" state (green by default) ─────────────────────────
   Lives here (not only in the ajax styles) because active="true" can be set
   on ANY button, ajax or not, and must be coloured on page load. The selectors
   below out-rank the open-panel :hover / :active rules above, so the colour
   is retained on mouse hover, keyboard focus and press.
   doneColor="..." sets --gt-done-color inline on ONE button: solid colour plus
   a soft glow of the same colour. Without it the green defaults apply.   */
.glass2-user-card-btn.glass2-user-card-btn--done {
  background: var(--gt-done-color, rgba(16, 185, 129, 0.55));
  border-color: rgba(255, 255, 255, 0.7);
  box-shadow: 0 4px 14px rgba(0,0,0,0.22),
              0 0 16px var(--gt-done-color, transparent),
              inset 0 1px 0 rgba(255,255,255,0.38);
}
.glass2-user-card.gt-panel-open .glass2-user-card-btn.glass2-user-card-btn--done:focus,
.glass2-user-card.gt-panel-open .glass2-user-card-btn.glass2-user-card-btn--done:focus-visible,
.glass2-user-card.gt-panel-open .glass2-user-card-btn.glass2-user-card-btn--done:active {
  background: var(--gt-done-color, rgba(16, 185, 129, 0.55));
  border-color: rgba(255, 255, 255, 0.7);
}
@media (hover: hover) and (pointer: fine) {
  .glass2-user-card.gt-panel-open .glass2-user-card-btn.glass2-user-card-btn--done:hover {
    background: var(--gt-done-color, rgba(16, 185, 129, 0.72));
    border-color: rgba(255, 255, 255, 0.8);
    -webkit-filter: brightness(1.12);
            filter: brightness(1.12);
  }
}
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .glass2-user-card-btn.glass2-user-card-btn--done {
    background: var(--gt-done-color, rgba(16, 185, 129, 0.7));
  }
}

@media (prefers-reduced-motion: reduce) {
  .glass2-user-card-btn {
    transition: none !important;
    -webkit-transform: none !important;
            transform: none !important;
  }
}
</style>
'''
  }

  /** CSS for ajax buttons: in-flight (busy) state. The "done" state is in emitButtonStyle(). */
  private void emitAjaxStyle() {
    if (request.getAttribute(AJAX_STYLE_SENTINEL)) return
    request.setAttribute(AJAX_STYLE_SENTINEL, true)
    out << '''
<style id="glass2-user-card-ajax-styles">
/* In flight: dimmed, "progress" cursor, pulsing icon. !important is needed to
   beat the open-panel rule that forces opacity:1 on every button. */
.glass2-user-card-btn.glass2-user-card-btn--busy {
  cursor: progress;
  opacity: 0.55 !important;
}
.glass2-user-card-btn.glass2-user-card-btn--busy i {
  animation: glass2-btn-pulse 0.9s ease-in-out infinite;
}
@keyframes glass2-btn-pulse {
  0%, 100% { opacity: 1; }
  50%      { opacity: 0.35; }
}

@media (prefers-reduced-motion: reduce) {
  .glass2-user-card-btn.glass2-user-card-btn--busy i {
    animation: none !important;
  }
}
</style>
'''
  }

  /**
   * CSS for the shared message modal. The modal itself is built by JS and
   * appended to <body> (outside the cards), so none of it is clipped by the
   * card's overflow:hidden. Only .glass2-msg-modal is styled here; other
   * Bootstrap modals on the page are untouched.
   */
  private void emitModalStyle() {
    if (request.getAttribute(MODAL_STYLE_SENTINEL)) return
    request.setAttribute(MODAL_STYLE_SENTINEL, true)
    out << '''
<style id="glass2-user-card-modal-styles">
.glass2-msg-modal {
  font-family: 'Inter', -apple-system, 'Segoe UI', Roboto, sans-serif;
}
.glass2-msg-modal .modal-content {
  color: #ffffff;
  background: rgba(26, 22, 52, 0.84);
  border: 1px solid rgba(255,255,255,0.22);
  border-radius: 20px;
  box-shadow: 0 24px 64px rgba(0,0,0,0.45);
  -webkit-backdrop-filter: blur(18px) saturate(150%);
          backdrop-filter: blur(18px) saturate(150%);
}
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .glass2-msg-modal .modal-content { background: rgba(26, 22, 52, 0.97); }
}
.glass2-msg-modal .modal-header,
.glass2-msg-modal .modal-footer {
  border-color: rgba(255,255,255,0.12);
}
.glass2-msg-modal .modal-title {
  font-size: 1.1rem;
  font-weight: 700;
  letter-spacing: -0.01em;
}
.glass2-msg-modal .form-label {
  font-size: 0.85rem;
  font-weight: 600;
  color: rgba(255,255,255,0.88);
}
.glass2-msg-modal .glass2-msg-modal-text {
  color: #ffffff;
  background: rgba(255,255,255,0.10);
  border: 1px solid rgba(255,255,255,0.28);
  border-radius: 12px;
  resize: vertical;
  min-height: 6.5rem;
}
.glass2-msg-modal .glass2-msg-modal-text::placeholder {
  color: rgba(255,255,255,0.5);
}
.glass2-msg-modal .glass2-msg-modal-text:focus {
  color: #ffffff;
  background: rgba(255,255,255,0.14);
  border-color: #b9b0ff;
  box-shadow: 0 0 0 0.2rem rgba(106, 92, 255, 0.35);
}
.glass2-msg-modal .glass2-msg-modal-hint {
  color: rgba(255,255,255,0.62);
  font-size: 0.78rem;
}
.glass2-msg-modal .glass2-msg-modal-cancel {
  color: #ffffff;
  background: rgba(255,255,255,0.12);
  border: 1px solid rgba(255,255,255,0.28);
  border-radius: 12px;
}
.glass2-msg-modal .glass2-msg-modal-cancel:hover {
  background: rgba(255,255,255,0.2);
  color: #ffffff;
}
.glass2-msg-modal .glass2-msg-modal-submit {
  color: #ffffff;
  font-weight: 600;
  background: linear-gradient(135deg, #6a5cff 0%, #b06ab3 100%);
  border: 1px solid rgba(255,255,255,0.35);
  border-radius: 12px;
  box-shadow: 0 6px 18px rgba(106, 92, 255, 0.4);
}
.glass2-msg-modal .glass2-msg-modal-submit:hover,
.glass2-msg-modal .glass2-msg-modal-submit:focus {
  color: #ffffff;
  -webkit-filter: brightness(1.1);
          filter: brightness(1.1);
}
</style>
'''
  }

  private void emitScript() {
    if (request.getAttribute(SCRIPT_SENTINEL)) return
    request.setAttribute(SCRIPT_SENTINEL, true)
    out << '''
<script id="glass2-user-card-script">
(function () {
  'use strict';

  var OPEN_CLASS = 'gt-panel-open';
  var canHover = window.matchMedia && window.matchMedia('(hover: hover) and (pointer: fine)').matches;

  function closeCard(card) {
    card.classList.remove(OPEN_CLASS);
  }

  function openCard(card) {
    card.classList.add(OPEN_CLASS);
  }

  function closeAllExcept(exceptCard) {
    document.querySelectorAll('.glass2-user-card.' + OPEN_CLASS).forEach(function (card) {
      if (card !== exceptCard) closeCard(card);
    });
  }

  document.addEventListener('DOMContentLoaded', function () {
    document.querySelectorAll('.glass2-user-card').forEach(function (card) {
      // Cards without action buttons have no panel — nothing to open.
      if (!card.querySelector('[data-gt-panel]')) return;

      var trigger = card.querySelector('[data-gt-trigger]');

      // Real mouse hover (fine pointer, hover-capable) opens/closes naturally.
      if (canHover) {
        card.addEventListener('mouseenter', function () {
          closeAllExcept(card);
          openCard(card);
        });
        card.addEventListener('mouseleave', function () {
          closeCard(card);
        });
      }

      // Keyboard focus entering/leaving the card (Tab navigation).
      card.addEventListener('focusin', function () {
        closeAllExcept(card);
        openCard(card);
      });
      card.addEventListener('focusout', function (e) {
        if (!card.contains(e.relatedTarget)) closeCard(card);
      });

      // Tapping/clicking the icon toggles the panel — primary trigger for
      // touch devices, also usable on desktop.
      if (trigger) {
        trigger.addEventListener('click', function (e) {
          e.preventDefault();
          e.stopPropagation();
          var isOpen = card.classList.contains(OPEN_CLASS);
          closeAllExcept(card);
          if (isOpen) { closeCard(card); } else { openCard(card); }
        });
      }
    });

    // Clicking/tapping anywhere outside a currently-open card closes it.
    document.addEventListener('click', function (e) {
      document.querySelectorAll('.glass2-user-card.' + OPEN_CLASS).forEach(function (card) {
        if (!card.contains(e.target)) closeCard(card);
      });
    });

    // Escape closes any open panel.
    document.addEventListener('keydown', function (e) {
      if (e.key === 'Escape' || e.key === 'Esc') {
        document.querySelectorAll('.glass2-user-card.' + OPEN_CLASS).forEach(closeCard);
      }
    });
  });
})();
</script>
'''
  }

  /**
   * Tooltip behaviour for the buttons. Uses ONE bubble element
   * (.glass-tooltip-portal, styled by glass:tooltipStyles) appended to <body>
   * and positioned in page coordinates, so the card's overflow:hidden and
   * stacking contexts can never clip it. Event delegation = works for cards
   * added to the DOM after load.
   *
   * Two custom events keep it in step with the ajax/modal scripts:
   *   glass2-tooltip-update (bubbles from a button) - its data-gt-tooltip text
   *                         changed (Show interest <-> Revoke interest): redraw
   *   glass2-tooltip-hide   (on document) - hide the bubble (a modal is opening)
   */
  private void emitButtonScript() {
    if (request.getAttribute(BUTTON_SCRIPT_SENTINEL)) return
    request.setAttribute(BUTTON_SCRIPT_SENTINEL, true)
    out << '''
<script id="glass2-user-card-button-script">
(function () {
  'use strict';

  var BTN = '.glass2-user-card-btn';
  var VISIBLE = 'glass2-tt-visible';
  var LONG_PRESS_MS = 450;
  var TOUCH_HIDE_MS = 1800;
  var EDGE = 8;

  var tip = null;
  var activeBtn = null;
  var pressTimer = 0;
  var hideTimer = 0;
  var suppressClick = false;
  var lastTouchAt = 0;

  var canHover = window.matchMedia && window.matchMedia('(hover: hover) and (pointer: fine)').matches;

  function closest(el, sel) {
    while (el && el.nodeType === 1) {
      var m = el.matches || el.msMatchesSelector || el.webkitMatchesSelector;
      if (m && m.call(el, sel)) return el;
      el = el.parentNode;
    }
    return null;
  }

  function ensureTip() {
    if (tip) return tip;
    tip = document.createElement('div');
    tip.className = 'glass-tooltip-portal';
    tip.id = 'glass2-card-tooltip';
    tip.setAttribute('role', 'tooltip');
    document.body.appendChild(tip);
    return tip;
  }

  function gapPx() {
    var v = window.getComputedStyle(document.documentElement).getPropertyValue('--tt-gap');
    var n = parseFloat(v);
    return isNaN(n) ? 8 : n;
  }

  function hide() {
    clearTimeout(hideTimer);
    if (tip) tip.classList.remove(VISIBLE);
    if (activeBtn) {
      activeBtn.removeAttribute('aria-describedby');
      activeBtn = null;
    }
  }

  function show(btn) {
    var text = btn.getAttribute('data-gt-tooltip');
    if (!text) return;
    clearTimeout(hideTimer);
    if (activeBtn && activeBtn !== btn) activeBtn.removeAttribute('aria-describedby');

    var t = ensureTip();
    t.textContent = text;
    // Reset to the origin first so the measured width is not squeezed by a
    // previous position near the right edge of the viewport.
    t.style.left = '0px';
    t.style.top = '0px';

    var r = btn.getBoundingClientRect();
    var sx = window.pageXOffset || document.documentElement.scrollLeft || 0;
    var sy = window.pageYOffset || document.documentElement.scrollTop || 0;
    var vw = document.documentElement.clientWidth;
    var w = t.offsetWidth;
    var h = t.offsetHeight;
    var gap = gapPx();

    var left = r.left + sx + r.width / 2 - w / 2;
    left = Math.max(sx + EDGE, Math.min(left, sx + vw - w - EDGE));

    // Prefer above the button; flip below when there is no room.
    var top = r.top + sy - h - gap;
    if (r.top - h - gap < EDGE) top = r.bottom + sy + gap;

    t.style.left = left + 'px';
    t.style.top = top + 'px';

    activeBtn = btn;
    btn.setAttribute('aria-describedby', t.id);
    t.classList.add(VISIBLE);
  }

  // ── Mouse ──────────────────────────────────────────────────────────────
  document.addEventListener('mouseover', function (e) {
    if (!canHover) return;
    var b = closest(e.target, BTN);
    if (b && !b.contains(e.relatedTarget)) show(b);
  });
  document.addEventListener('mouseout', function (e) {
    var b = closest(e.target, BTN);
    if (b && !b.contains(e.relatedTarget)) hide();
  });

  // ── Keyboard ───────────────────────────────────────────────────────────
  document.addEventListener('focusin', function (e) {
    var b = closest(e.target, BTN);
    if (!b) return;
    var visible = true;
    try { visible = b.matches(':focus-visible'); } catch (err) { /* old browser: show */ }
    if (visible) show(b);
  });
  document.addEventListener('focusout', function (e) {
    if (closest(e.target, BTN)) hide();
  });
  document.addEventListener('keydown', function (e) {
    if (e.key === 'Escape' || e.key === 'Esc') hide();
  });

  // ── Touch: long-press shows the tooltip without navigating ─────────────
  document.addEventListener('touchstart', function (e) {
    lastTouchAt = Date.now();
    suppressClick = false;
    clearTimeout(pressTimer);
    var b = closest(e.target, BTN);
    if (!b) { hide(); return; }
    if (!b.getAttribute('data-gt-tooltip')) return;
    pressTimer = setTimeout(function () {
      suppressClick = true;
      show(b);
    }, LONG_PRESS_MS);
  }, false);

  function endPress() {
    clearTimeout(pressTimer);
    if (activeBtn && suppressClick) {
      hideTimer = setTimeout(hide, TOUCH_HIDE_MS);
      // Safety net: never let a swallowed-click flag outlive the gesture.
      setTimeout(function () { suppressClick = false; }, 700);
    }
  }
  document.addEventListener('touchend', endPress, false);
  document.addEventListener('touchcancel', function () {
    clearTimeout(pressTimer);
    suppressClick = false;
    hide();
  }, false);
  document.addEventListener('touchmove', function () {
    clearTimeout(pressTimer);   // the finger is scrolling, not pressing
  }, false);

  // A long-press must not also follow the link on release.
  document.addEventListener('click', function (e) {
    if (suppressClick && closest(e.target, BTN)) {
      e.preventDefault();
      e.stopPropagation();
      suppressClick = false;
    }
  }, true);

  // Suppress the native long-press context menu on the buttons (touch only,
  // so desktop right-click -> "Open in new tab" keeps working).
  document.addEventListener('contextmenu', function (e) {
    if (closest(e.target, BTN) && Date.now() - lastTouchAt < 1500) e.preventDefault();
  });

  // ── Custom events from the ajax / modal scripts ────────────────────────
  // A toggle changed the text of the button that is showing the bubble: redraw it.
  document.addEventListener('glass2-tooltip-update', function (e) {
    if (activeBtn && activeBtn === closest(e.target, BTN)) show(activeBtn);
  });
  // A modal is about to open over the page: the bubble must not stay behind.
  document.addEventListener('glass2-tooltip-hide', hide);

  // ── Housekeeping ───────────────────────────────────────────────────────
  window.addEventListener('scroll', hide, true);
  window.addEventListener('resize', hide);
})();
</script>
'''
  }

  /**
   * Odd/even click alternation for buttons that declare altController /
   * altAction / altParams. Each such <a> carries data-gt-href-odd (primary
   * link) and data-gt-href-even (alternate link). One delegated CAPTURE-phase
   * click listener counts that button's clicks (1, 2, 3, ...) and writes the
   * matching link into the <a>'s href BEFORE the browser follows it (plain
   * links) or the fetch() handler reads it (ajax buttons) — so target,
   * modifier keys and the ajax method keep working untouched.
   *
   * A button rendered with active="true" starts with data-gt-clicks="1", so
   * its first click here becomes click 2 (the alternate / undo target).
   *
   * Clicks already cancelled (long-press tooltip) or ignored (ajax button
   * still busy) are not counted. No backslashes (Groovy ''' string).
   */
  private void emitAltScript() {
    if (request.getAttribute(ALT_SCRIPT_SENTINEL)) return
    request.setAttribute(ALT_SCRIPT_SENTINEL, true)
    out << '''
<script id="glass2-user-card-alt-script">
(function () {
  'use strict';

  // Guard against the script being included twice on a page.
  if (window.__glass2UserCardAltBound) return;
  window.__glass2UserCardAltBound = true;

  var ALT_BTN = '[data-gt-href-even]';

  function closest(el, sel) {
    while (el && el.nodeType === 1) {
      var m = el.matches || el.msMatchesSelector || el.webkitMatchesSelector;
      if (m && m.call(el, sel)) return el;
      el = el.parentNode;
    }
    return null;
  }

  document.addEventListener('click', function (e) {
    if (e.defaultPrevented) return;                        // e.g. swallowed long-press
    var btn = closest(e.target, ALT_BTN);
    if (!btn) return;
    if (btn.getAttribute('aria-busy') === 'true') return;  // ajax click that will be ignored

    var count = (parseInt(btn.getAttribute('data-gt-clicks'), 10) || 0) + 1;   // 1, 2, 3, ...
    btn.setAttribute('data-gt-clicks', String(count));

    var url = (count % 2 === 1)
      ? btn.getAttribute('data-gt-href-odd')     // odd  -> controller / action
      : btn.getAttribute('data-gt-href-even');   // even -> altController / altAction
    if (url) btn.setAttribute('href', url);
  }, true);
})();
</script>
'''
  }

  /**
   * fetch() handler for buttons rendered with ajax="true". One delegated click
   * listener on the document, so it also works for cards added after load.
   *
   * The response STATUS picks the snackbar type and the JSON "message" field
   * (when present) is the text. It deliberately contains no backslashes: this
   * is a Groovy ''' string, where a backslash is an escape character.
   *
   * Done state: for alternating buttons it is ADDED after a successful odd click
   * and REMOVED after a successful even click; for single-target buttons it is
   * added after any success. A failed call rolls back the click counter of an
   * alternating button so the odd/even sequence stays in sync with the server.
   * If the JSON carries a boolean "active", an alternating button follows that
   * instead (state, click counter and tooltip), success or failure.
   *
   * Message modal: a button with data-gt-modal on its PRIMARY (odd) click asks
   * window.__glass2UserCardAskMessage (modal script) for the text first; the
   * fetch happens only on submit. Cancel = no call, click not counted.
   */
  private void emitAjaxScript() {
    if (request.getAttribute(AJAX_SCRIPT_SENTINEL)) return
    request.setAttribute(AJAX_SCRIPT_SENTINEL, true)
    out << '''
<script id="glass2-user-card-ajax-script">
(function () {
  'use strict';

  // Guard against the script being included twice on a page.
  if (window.__glass2UserCardAjaxBound) return;
  window.__glass2UserCardAjaxBound = true;

  var AJAX_BTN = '[data-gt-ajax]';
  var BUSY_CLASS = 'glass2-user-card-btn--busy';
  var DONE_CLASS = 'glass2-user-card-btn--done';

  // Used when the server answers without a JSON "message".
  var DEFAULT_MESSAGES = {
    400: 'That request was not valid.',
    401: 'Your session has expired. Please sign in again.',
    403: 'You do not have permission to do that.',
    404: 'We could not find that profile.',
    405: 'That action is not allowed here.',
    409: 'That has already been done.',
    422: 'That request could not be processed.',
    429: 'Too many requests. Please wait a moment and try again.'
  };

  function closest(el, sel) {
    while (el && el.nodeType === 1) {
      var m = el.matches || el.msMatchesSelector || el.webkitMatchesSelector;
      if (m && m.call(el, sel)) return el;
      el = el.parentNode;
    }
    return null;
  }

  // Shows the message in the glass snackbar (glass:snackbarStyles).
  function notify(message, type) {
    var duration = (type === 'error') ? 7000 : 5000;
    if (window.SnackbarSystem && typeof window.SnackbarSystem.show === 'function') {
      window.SnackbarSystem.show(message, type, duration);
    } else if (window.console) {
      (type === 'error' ? console.error : console.log).call(console, message);
    }
  }

  // HTTP status -> snackbar type.
  function typeFor(status, data) {
    if (status >= 200 && status < 300) {
      return (data && data.success === false) ? 'warning' : 'success';
    }
    if (status === 400 || status === 401 || status === 405 ||
        status === 409 || status === 422 || status === 429) {
      return 'warning';
    }
    return 'error';   // 403, 404, 5xx and anything unexpected
  }

  function messageFor(status, data) {
    if (data && typeof data.message === 'string' && data.message) return data.message;
    if (status >= 200 && status < 300) return 'Done.';
    if (status >= 500) return 'Something went wrong on our side. Please try again.';
    return DEFAULT_MESSAGES[status] || ('Request failed (HTTP ' + status + ').');
  }

  function parse(res) {
    return res.text().then(function (text) {
      var data = null;
      try { data = text ? JSON.parse(text) : null; } catch (err) { data = null; }
      return { res: res, data: data };
    });
  }

  function isAlternating(btn) {
    return btn.hasAttribute('data-gt-href-even');
  }

  // A failed/ignored call must not consume a click of an alternating button.
  function undoCount(btn) {
    if (!isAlternating(btn)) return;
    var c = parseInt(btn.getAttribute('data-gt-clicks'), 10) || 0;
    btn.setAttribute('data-gt-clicks', String(Math.max(0, c - 1)));
  }

  // Is the click that was just counted a PRIMARY (odd) one? Single-target buttons: always.
  function isPrimaryClick(btn) {
    if (!isAlternating(btn)) return true;
    return ((parseInt(btn.getAttribute('data-gt-clicks'), 10) || 0) % 2) === 1;
  }

  // Swaps the tooltip text (and aria-label unless it was given explicitly) and
  // tells the tooltip script to redraw the bubble if it is showing.
  function setTooltip(btn, text) {
    if (!text) return;
    btn.setAttribute('data-gt-tooltip', text);
    if (btn.hasAttribute('data-gt-aria-sync')) btn.setAttribute('aria-label', text);
    try {
      btn.dispatchEvent(new CustomEvent('glass2-tooltip-update', { bubbles: true }));
    } catch (err) { /* very old browser: the bubble refreshes on the next hover */ }
  }

  // Server says the alternating button is on/off: follow it.
  // on  -> done colour, counter 1 (next click = alternate), alternate tooltip
  // off -> normal,      counter 0 (next click = primary),   primary tooltip
  function applyState(btn, on) {
    btn.setAttribute('data-gt-clicks', on ? '1' : '0');
    if (on) { btn.classList.add(DONE_CLASS); } else { btn.classList.remove(DONE_CLASS); }
    setTooltip(btn, btn.getAttribute(on ? 'data-gt-tooltip-even' : 'data-gt-tooltip-odd'));
  }

  function handle(btn, result, wasOdd) {
    var res = result.res;
    var data = result.data;
    var status = res.status;
    var ctype = res.headers.get('content-type') || '';

    // A redirected HTML page instead of JSON usually means the session ended
    // and Spring Security sent the request to the login page.
    if (!data && res.redirected && ctype.indexOf('text/html') !== -1 &&
        status >= 200 && status < 300) {
      status = 401;
    }

    notify(messageFor(status, data), typeFor(status, data));

    var ok = status >= 200 && status < 300 && !(data && data.success === false);
    var alternating = isAlternating(btn);

    if (alternating && data && typeof data.active === 'boolean') {
      applyState(btn, data.active);            // the server is authoritative
    } else if (ok) {
      if (alternating) {
        // odd click = activated (done colour), even click = undone (normal)
        if (wasOdd) {
          btn.classList.add(DONE_CLASS);
          setTooltip(btn, btn.getAttribute('data-gt-tooltip-even'));
        } else {
          btn.classList.remove(DONE_CLASS);
          setTooltip(btn, btn.getAttribute('data-gt-tooltip-odd'));
        }
      } else {
        btn.classList.add(DONE_CLASS);
      }
    } else {
      undoCount(btn);
    }
  }

  // message: optional text from the modal; sent as a form field (or query param for GET/DELETE)
  function run(btn, message) {
    // For alternating buttons the alt script has already counted this click and
    // put the link of THIS click (odd -> primary, even -> alternate) into the href.
    var url = btn.getAttribute('href');
    if (!url) { undoCount(btn); return; }
    var method = (btn.getAttribute('data-gt-method') || 'POST').toUpperCase();
    var wasOdd = ((parseInt(btn.getAttribute('data-gt-clicks'), 10) || 0) % 2) === 1;

    var headers = {
      'Accept': 'application/json',
      'X-Requested-With': 'XMLHttpRequest'
    };
    var init = { method: method, credentials: 'same-origin', headers: headers };

    if (message) {
      var field = btn.getAttribute('data-gt-modal-param') || 'message';
      if (method === 'GET' || method === 'DELETE') {
        url += (url.indexOf('?') === -1 ? '?' : '&') + encodeURIComponent(field) + '=' + encodeURIComponent(message);
      } else {
        var form = new URLSearchParams();
        form.append(field, message);
        headers['Content-Type'] = 'application/x-www-form-urlencoded;charset=UTF-8';
        init.body = form.toString();
      }
    }

    btn.setAttribute('aria-busy', 'true');
    btn.classList.add(BUSY_CLASS);

    function finish() {
      btn.removeAttribute('aria-busy');
      btn.classList.remove(BUSY_CLASS);
    }

    fetch(url, init)
      .then(parse)
      .then(function (result) {
        finish();
        handle(btn, result, wasOdd);
      })
      .catch(function () {
        finish();
        undoCount(btn);
        notify('Network error. Please check your connection and try again.', 'error');
      });
  }

  document.addEventListener('click', function (e) {
    var btn = closest(e.target, AJAX_BTN);
    if (!btn) return;
    e.preventDefault();                                   // never navigate
    if (btn.getAttribute('aria-busy') === 'true') return; // ignore double clicks

    // Primary click on a message-modal button: ask for the text first, call only on submit.
    if (btn.hasAttribute('data-gt-modal') && isPrimaryClick(btn) &&
        typeof window.__glass2UserCardAskMessage === 'function') {
      try {
        document.dispatchEvent(new CustomEvent('glass2-tooltip-hide'));
      } catch (err) { /* very old browser */ }
      var opened = window.__glass2UserCardAskMessage(
        btn,
        function (message) { run(btn, message); },   // submitted
        function () { undoCount(btn); }              // cancelled: nothing was sent
      );
      if (!opened) undoCount(btn);                   // a modal is already open
      return;
    }

    run(btn, null);
  });
})();
</script>
'''
  }

  /**
   * ONE shared Bootstrap 5 modal for every message-modal button. Built lazily on
   * first use and appended to <body>, so the cards' overflow:hidden / transforms
   * cannot affect it. Exposes window.__glass2UserCardAskMessage(btn, onSubmit,
   * onCancel) -> boolean (false = a modal is already open) for the ajax script.
   *
   * Texts come from the clicked button's data-gt-modal-* attributes and are set
   * with textContent / property assignment (never innerHTML), so they cannot
   * inject markup. No backslashes (Groovy ''' string).
   */
  private void emitModalScript() {
    if (request.getAttribute(MODAL_SCRIPT_SENTINEL)) return
    request.setAttribute(MODAL_SCRIPT_SENTINEL, true)
    out << '''
<script id="glass2-user-card-modal-script">
(function () {
  'use strict';

  // Guard against the script being included twice on a page.
  if (window.__glass2UserCardModalBound) return;
  window.__glass2UserCardModalBound = true;

  var modalEl = null;
  var bsModal = null;
  var titleEl = null;
  var labelEl = null;
  var textEl = null;
  var counterEl = null;
  var submitEl = null;
  var current = null;   // { onSubmit, onCancel, submitted } while a request is being collected

  function updateCounter() {
    counterEl.textContent = textEl.value.length + ' / ' + (textEl.maxLength > 0 ? textEl.maxLength : '');
  }

  function build() {
    if (modalEl) return;

    modalEl = document.createElement('div');
    modalEl.className = 'modal fade glass2-msg-modal';
    modalEl.id = 'glass2-msg-modal';
    modalEl.setAttribute('tabindex', '-1');
    modalEl.setAttribute('aria-hidden', 'true');
    modalEl.setAttribute('aria-labelledby', 'glass2-msg-modal-title');
    modalEl.innerHTML =
      '<div class="modal-dialog modal-dialog-centered">' +
        '<div class="modal-content">' +
          '<div class="modal-header">' +
            '<h5 class="modal-title" id="glass2-msg-modal-title"></h5>' +
            '<button type="button" class="btn-close btn-close-white" data-bs-dismiss="modal" aria-label="Close"></button>' +
          '</div>' +
          '<div class="modal-body">' +
            '<label class="form-label" for="glass2-msg-modal-text" id="glass2-msg-modal-label"></label>' +
            '<textarea class="form-control glass2-msg-modal-text" id="glass2-msg-modal-text" rows="4"></textarea>' +
            '<div class="d-flex justify-content-between mt-2 glass2-msg-modal-hint">' +
              '<span>Ctrl + Enter to send</span>' +
              '<span id="glass2-msg-modal-counter"></span>' +
            '</div>' +
          '</div>' +
          '<div class="modal-footer">' +
            '<button type="button" class="btn glass2-msg-modal-cancel" data-bs-dismiss="modal">Cancel</button>' +
            '<button type="button" class="btn glass2-msg-modal-submit" id="glass2-msg-modal-submit"></button>' +
          '</div>' +
        '</div>' +
      '</div>';
    document.body.appendChild(modalEl);

    titleEl = modalEl.querySelector('#glass2-msg-modal-title');
    labelEl = modalEl.querySelector('#glass2-msg-modal-label');
    textEl = modalEl.querySelector('#glass2-msg-modal-text');
    counterEl = modalEl.querySelector('#glass2-msg-modal-counter');
    submitEl = modalEl.querySelector('#glass2-msg-modal-submit');
    bsModal = new window.bootstrap.Modal(modalEl);

    textEl.addEventListener('input', updateCounter);
    textEl.addEventListener('keydown', function (e) {
      if (e.key === 'Enter' && (e.ctrlKey || e.metaKey)) {
        e.preventDefault();
        submitEl.click();
      }
    });

    submitEl.addEventListener('click', function () {
      if (!current || current.submitted) return;
      current.submitted = true;
      var text = textEl.value.trim();
      var done = current.onSubmit;
      bsModal.hide();
      done(text);                      // the ONLY place the ajax call is started
    });

    modalEl.addEventListener('shown.bs.modal', function () {
      textEl.focus();
    });
    modalEl.addEventListener('hidden.bs.modal', function () {
      var pending = current;
      current = null;
      if (pending && !pending.submitted) pending.onCancel();   // closed without sending
    });
  }

  window.__glass2UserCardAskMessage = function (btn, onSubmit, onCancel) {
    // Bootstrap JS missing: do not block the action, send it without a message.
    if (!window.bootstrap || !window.bootstrap.Modal) {
      if (window.console) console.warn('glass2:userCardButton messageModal needs Bootstrap 5 JS; sending without a message.');
      onSubmit('');
      return true;
    }
    build();
    if (current) return false;

    var max = parseInt(btn.getAttribute('data-gt-modal-max'), 10) || 500;
    titleEl.textContent = btn.getAttribute('data-gt-modal-title') || 'Add a message';
    labelEl.textContent = btn.getAttribute('data-gt-modal-label') || 'Message (optional)';
    textEl.placeholder = btn.getAttribute('data-gt-modal-placeholder') || '';
    textEl.maxLength = max;
    textEl.value = '';
    submitEl.textContent = btn.getAttribute('data-gt-modal-submit') || 'Send';
    updateCounter();

    current = { onSubmit: onSubmit, onCancel: onCancel, submitted: false };
    bsModal.show();
    return true;
  };
})();
</script>
'''
  }
}
