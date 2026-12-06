package com.murad.app.matrimony.pill
/*
 * com.murad.app.matrimony.pill.GlassPillTagLib  ->  grails-app/taglib/com.murad.app.matrimony.pill.GlassPillTagLib.groovy
 *
 * <ui:pill> renders a glassmorphic pill with a close button. Clicking the button
 * fires a fetch() request to a URL built from the tag's attributes:
 *
 *   request attribute "currentSlot" present : {ctx}/u/{slot}/{controller}/{action}?{params}
 *   request attribute "currentSlot" absent  : {ctx}/{controller}/{action}?{params}
 *
 * Usage:
 *
 *   <ui:pill controller="notification" action="dismiss"
 *            params="[id: note.id, source: 'inbox']" variant="info">
 *       New comment from Priya
 *   </ui:pill>
 *
 * Attributes
 *   controller      (required) controller name used in the URL
 *   action          action name; omitted from the URL when blank
 *   params          Map of query params; List/array values repeat the key; nulls are skipped
 *   method          HTTP method for the fetch call (default POST)
 *   variant         neutral | info | success | warning | danger (default neutral)
 *   id              DOM id of the pill
 *   class           extra CSS classes
 *   closeLabel      accessible label of the close button (default "Dismiss")
 *   errorLabel      message announced to screen readers on failure
 *   removeOnSuccess remove the pill from the DOM after a 2xx response (default true)
 *   timeout         request timeout in ms (default 15000)
 *   stagger         entrance stagger step in ms between pills (default 60); 0 or false disables the entrance
 *   group           pills with the same group name stagger together (default "default")
 *   nonce           CSP nonce applied to the inline <style> and <script>
 *
 * DOM events (bubble from the pill element)
 *   pill:close   cancelable, fired before the request; detail {url, method}
 *   pill:closed  fired after a successful response;      detail {url, method, status, response}
 *   pill:error   fired when the request fails/times out;  detail {url, method, status, error}
 *
 * If the page has <meta name="_csrf"> and <meta name="_csrf_header"> (Spring Security),
 * the token is sent automatically as that header.
 *
 * Browser support: evergreen Chrome, Edge, Firefox, Safari (desktop + mobile).
 * Backdrop blur degrades to a more opaque surface where unsupported.
 */

class GlassPillTagLib {

  static namespace = 'ui'
  static defaultEncodeAs = [taglib: 'none']

  private static final String SLOT_ATTRIBUTE = 'currentSlot'
  private static final String ASSETS_FLAG = 'ui.glassPill.assetsRendered'
  private static final List<String> VARIANTS = ['neutral', 'info', 'success', 'warning', 'danger']
  private static final String STAGGER_FLAG = 'ui.glassPill.staggerCounters'
  private static final int DEFAULT_STAGGER_MS = 60
  private static final int MAX_STAGGER_INDEX = 10   // caps the total delay so long lists don't crawl in

  Closure pill = { Map attrs, Closure body ->
    String controller = attrs.controller?.toString()?.trim()
    if (!controller) {
      throwTagError("Tag [ui:pill] is missing required attribute [controller]")
    }

    String variant = attrs.variant?.toString()?.toLowerCase()
    if (!VARIANTS.contains(variant)) {
      variant = 'neutral'
    }

    String method = (attrs.method ?: 'POST').toString().toUpperCase()
    String url = buildUrl(controller, attrs.action?.toString()?.trim(), attrs.params)
    String closeLabel = attrs.closeLabel ?: 'Dismiss'
    String errorLabel = attrs.errorLabel ?: "Couldn't dismiss. Try again."
    boolean remove = attrs.removeOnSuccess == null ? true : attrs.removeOnSuccess.toString() != 'false'
    int timeout = (attrs.timeout ?: 15000) as int

    String enterClass = ''
    String enterStyle = ''
    int step = staggerStep(attrs.stagger)
    if (step > 0) {
      int index = nextStaggerIndex(attrs.group?.toString() ?: 'default')
      enterClass = ' gl-pill--enter'
      enterStyle = """ style="--gl-i:${index};--gl-step:${step}ms\""""
    }

    renderAssets(attrs.nonce?.toString())

    String idAttr = attrs.id ? """ id="${esc(attrs.id)}\"""" : ''
    String extraClass = attrs['class'] ? " ${esc(attrs['class'])}" : ''

    out << """<span class="gl-pill gl-pill--${variant}${enterClass}${extraClass}"${idAttr}${enterStyle}>"""
    out << """<span class="gl-pill__dot" aria-hidden="true"></span>"""
    out << """<span class="gl-pill__body">"""
    out << (body ? body() : '')
    out << """</span>"""
    out << """<button type="button" class="gl-pill__close" data-gl-pill-close"""
    out << """ data-url="${esc(url)}" data-method="${esc(method)}" data-timeout="${timeout}\""""
    out << """ data-remove="${remove}" data-error-text="${esc(errorLabel)}\""""
    out << """ aria-label="${esc(closeLabel)}" title="${esc(closeLabel)}">"""
    out << """<svg class="gl-pill__x" viewBox="0 0 12 12" width="10" height="10" aria-hidden="true" focusable="false">"""
    out << """<path d="M2 2l8 8M10 2l-8 8" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"/></svg>"""
    out << """<span class="gl-pill__spin" aria-hidden="true"></span>"""
    out << """</button>"""
    out << """<span class="gl-pill__sr" role="status" aria-live="polite"></span>"""
    out << """</span>"""
  }

  // ---------------------------------------------------------------- URL building

  private String buildUrl(String controller, String action, Object queryParams) {
    StringBuilder sb = new StringBuilder(request.contextPath ?: '')

    def slot = request.getAttribute(SLOT_ATTRIBUTE)
    if (slot != null && slot.toString().trim()) {
      sb << '/u/' << enc(slot.toString().trim())
    }

    sb << '/' << enc(controller)
    if (action) {
      sb << '/' << enc(action)
    }

    String query = buildQuery(queryParams)
    if (query) {
      sb << '?' << query
    }
    sb.toString()
  }

  private String buildQuery(Object queryParams) {
    if (!(queryParams instanceof Map)) {
      return ''
    }
    List<String> pairs = []
    ((Map) queryParams).each { k, v ->
      if (k == null || v == null) {
        return
      }
      Collection values = (v instanceof Collection) ? (Collection) v :
        (v instanceof Object[]) ? Arrays.asList((Object[]) v) : [v]
      values.each { item ->
        if (item != null) {
          pairs << (enc(k.toString()) + '=' + enc(item.toString()))
        }
      }
    }
    pairs.join('&')
  }

  private static String enc(String value) {
    URLEncoder.encode(value, 'UTF-8').replace('+', '%20')
  }

  private static String esc(Object value) {
    value == null ? '' : value.toString().encodeAsHTML()
  }

  // ---------------------------------------------------------------- stagger

  private int staggerStep(Object value) {
    if (value == null) {
      return DEFAULT_STAGGER_MS
    }
    String text = value.toString().trim()
    if (text == 'false') {
      return 0
    }
    try {
      return Math.max(0, Integer.parseInt(text))
    } catch (NumberFormatException ignored) {
      return DEFAULT_STAGGER_MS
    }
  }

  // Position of this pill among the pills of its group rendered so far in this request.
  private int nextStaggerIndex(String group) {
    Map counters = (Map) request.getAttribute(STAGGER_FLAG)
    if (counters == null) {
      counters = [:]
      request.setAttribute(STAGGER_FLAG, counters)
    }
    int index = (counters[group] ?: 0) as int
    counters[group] = index + 1
    Math.min(index, MAX_STAGGER_INDEX)
  }

  // ---------------------------------------------------------------- shared assets (once per request)

  private void renderAssets(String nonce) {
    if (request.getAttribute(ASSETS_FLAG)) {
      return
    }
    request.setAttribute(ASSETS_FLAG, true)
    String n = nonce ? """ nonce="${esc(nonce)}\"""" : ''
    out << "<style${n}>${CSS}</style>"
    out << "<script${n}>${JS}</script>"
  }

  private static final String CSS = '''
.gl-pill{
  --gl-rgb:100,116,139;
  --gl-fg:#0f172a;
  --gl-hi:.62;--gl-lo:.22;--gl-tint:.14;
  --gl-edge:rgba(255,255,255,.55);
  --gl-edge-soft:rgba(255,255,255,.18);
  --gl-sheen:rgba(255,255,255,.7);
  position:relative;display:inline-flex;align-items:center;gap:.6em;
  box-sizing:border-box;max-width:100%;min-width:0;
  padding:.4em .45em .4em .95em;
  font:inherit;font-size:clamp(.8125rem,.78rem + .2vw,.9375rem);line-height:1.3;font-weight:500;
  letter-spacing:.005em;color:var(--gl-fg);
  border:1px solid var(--gl-edge);border-radius:999px;
  background:
    linear-gradient(135deg,rgba(255,255,255,var(--gl-hi)),rgba(255,255,255,var(--gl-lo))),
    rgba(var(--gl-rgb),var(--gl-tint));
  -webkit-backdrop-filter:blur(16px) saturate(170%);
  backdrop-filter:blur(16px) saturate(170%);
  box-shadow:
    0 10px 26px -12px rgba(var(--gl-rgb),.55),
    0 2px 6px -2px rgba(15,23,42,.12),
    inset 0 1px 0 var(--gl-sheen),
    inset 0 -1px 0 var(--gl-edge-soft);
  -webkit-font-smoothing:antialiased;
  transition:opacity .22s ease,transform .22s ease,box-shadow .2s ease;
}
.gl-pill--enter{
  animation:gl-pill-in .55s cubic-bezier(.34,1.4,.64,1) backwards;
  animation-delay:calc(var(--gl-i,0) * var(--gl-step,60ms));
}
.gl-pill--neutral{--gl-rgb:100,116,139}
.gl-pill--info{--gl-rgb:59,130,246}
.gl-pill--success{--gl-rgb:16,185,129}
.gl-pill--warning{--gl-rgb:245,158,11}
.gl-pill--danger{--gl-rgb:244,63,94}
.gl-pill--error{--gl-rgb:244,63,94;animation:gl-pill-shake .36s ease-in-out}

.gl-pill__dot{flex:none;width:.5em;height:.5em;border-radius:50%;
  background:rgb(var(--gl-rgb));box-shadow:0 0 0 .2em rgba(var(--gl-rgb),.2)}
.gl-pill__body{min-width:0;overflow-wrap:anywhere}

.gl-pill__close{
  position:relative;flex:none;display:inline-flex;align-items:center;justify-content:center;
  box-sizing:border-box;width:1.7em;height:1.7em;margin:0;padding:0;
  border:1px solid rgba(255,255,255,.4);border-radius:50%;
  background:rgba(var(--gl-rgb),.16);color:inherit;font:inherit;cursor:pointer;
  -webkit-appearance:none;appearance:none;
  -webkit-tap-highlight-color:transparent;touch-action:manipulation;
  -webkit-user-select:none;user-select:none;
  transition:background-color .18s ease,transform .18s ease;
}
.gl-pill__close::after{content:"";position:absolute;top:-.6em;right:-.6em;bottom:-.6em;left:-.6em;border-radius:50%}
.gl-pill__close:active{transform:scale(.88)}
.gl-pill__close:focus{outline:none}
.gl-pill__close:focus-visible{outline:2px solid rgb(var(--gl-rgb));outline-offset:2px}
.gl-pill__x{display:block}

.gl-pill__spin{display:none;box-sizing:border-box;width:.95em;height:.95em;border-radius:50%;
  border:2px solid rgba(var(--gl-rgb),.3);border-top-color:rgb(var(--gl-rgb));
  animation:gl-pill-spin .7s linear infinite}
.gl-pill__close[aria-busy="true"]{cursor:progress}
.gl-pill__close[aria-busy="true"] .gl-pill__x{display:none}
.gl-pill__close[aria-busy="true"] .gl-pill__spin{display:block}

.gl-pill--leaving{opacity:0;transform:scale(.9);pointer-events:none}
.gl-pill__sr{position:absolute;width:1px;height:1px;margin:-1px;padding:0;overflow:hidden;
  clip:rect(0,0,0,0);white-space:nowrap;border:0}

@media (hover:hover) and (pointer:fine){
  .gl-pill:hover{box-shadow:
    0 14px 30px -12px rgba(var(--gl-rgb),.65),
    0 2px 6px -2px rgba(15,23,42,.14),
    inset 0 1px 0 var(--gl-sheen),inset 0 -1px 0 var(--gl-edge-soft)}
  .gl-pill__close:hover{background:rgba(var(--gl-rgb),.3)}
}
@media (pointer:coarse){
  .gl-pill{padding-top:.5em;padding-bottom:.5em}
  .gl-pill__close{width:2em;height:2em}
  .gl-pill__close::after{top:-.45em;right:-.45em;bottom:-.45em;left:-.45em}
}
@media (max-width:30em){
  .gl-pill{display:flex;width:100%;border-radius:1.25rem}
  .gl-pill__body{flex:1 1 auto}
}

@media (prefers-color-scheme:dark){
  .gl-pill{
    --gl-fg:#f1f5f9;--gl-hi:.16;--gl-lo:.05;--gl-tint:.24;
    --gl-edge:rgba(255,255,255,.2);--gl-edge-soft:rgba(255,255,255,.05);--gl-sheen:rgba(255,255,255,.22);
  }
  .gl-pill__close{border-color:rgba(255,255,255,.18)}
}
html[data-theme="dark"] .gl-pill{
  --gl-fg:#f1f5f9;--gl-hi:.16;--gl-lo:.05;--gl-tint:.24;
  --gl-edge:rgba(255,255,255,.2);--gl-edge-soft:rgba(255,255,255,.05);--gl-sheen:rgba(255,255,255,.22);
}
html[data-theme="light"] .gl-pill{
  --gl-fg:#0f172a;--gl-hi:.62;--gl-lo:.22;--gl-tint:.14;
  --gl-edge:rgba(255,255,255,.55);--gl-edge-soft:rgba(255,255,255,.18);--gl-sheen:rgba(255,255,255,.7);
}

@supports not ((-webkit-backdrop-filter:blur(1px)) or (backdrop-filter:blur(1px))){
  .gl-pill{--gl-hi:.94;--gl-lo:.86}
}
@media (prefers-color-scheme:dark){
  @supports not ((-webkit-backdrop-filter:blur(1px)) or (backdrop-filter:blur(1px))){
    .gl-pill{background:rgba(30,41,59,.95)}
  }
}
@media (prefers-reduced-transparency:reduce){
  .gl-pill{-webkit-backdrop-filter:none;backdrop-filter:none;--gl-hi:.95;--gl-lo:.9}
}
@media (prefers-reduced-motion:reduce){
  .gl-pill,.gl-pill__close{transition:none}
  .gl-pill--enter,.gl-pill--error{animation:none}
  .gl-pill__spin{animation-duration:1.6s}
}
@media (forced-colors:active){
  .gl-pill{border-color:CanvasText;background:Canvas;color:CanvasText}
  .gl-pill__close{border-color:ButtonText}
  .gl-pill__close:focus-visible{outline-color:Highlight}
}
@keyframes gl-pill-spin{to{transform:rotate(360deg)}}
@keyframes gl-pill-in{from{opacity:0;transform:translateY(10px) scale(.92)}}
@keyframes gl-pill-shake{
  0%,100%{transform:translateX(0)}
  20%{transform:translateX(-4px)}
  40%{transform:translateX(4px)}
  60%{transform:translateX(-3px)}
  80%{transform:translateX(2px)}
}
'''

  private static final String JS = '''
(function () {
  if (window.__glPillReady) { return; }
  window.__glPillReady = true;

  function meta(name) {
    var m = document.querySelector('meta[name="' + name + '"]');
    return m ? m.getAttribute('content') : null;
  }

  function fire(el, name, detail, cancelable) {
    var ev;
    try {
      ev = new CustomEvent(name, { bubbles: true, cancelable: !!cancelable, detail: detail });
    } catch (e) {
      ev = document.createEvent('CustomEvent');
      ev.initCustomEvent(name, true, !!cancelable, detail);
    }
    return el.dispatchEvent(ev);
  }

  function announce(pill, text) {
    var sr = pill.querySelector('.gl-pill__sr');
    if (sr) { sr.textContent = text || ''; }
  }

  function leave(pill) {
    pill.classList.add('gl-pill--leaving');
    window.setTimeout(function () {
      if (pill.parentNode) { pill.parentNode.removeChild(pill); }
    }, 240);
  }

  function closePill(btn) {
    if (btn.getAttribute('aria-busy') === 'true') { return; }

    var pill = btn.closest('.gl-pill');
    var url = btn.getAttribute('data-url');
    var method = (btn.getAttribute('data-method') || 'POST').toUpperCase();
    var timeout = parseInt(btn.getAttribute('data-timeout'), 10) || 15000;
    var remove = btn.getAttribute('data-remove') !== 'false';
    var detail = { url: url, method: method };

    if (!fire(pill, 'pill:close', detail, true)) { return; }

    btn.setAttribute('aria-busy', 'true');
    pill.classList.remove('gl-pill--error');
    announce(pill, '');

    var headers = {
      'X-Requested-With': 'XMLHttpRequest',
      'Accept': 'application/json, text/plain, */*'
    };
    var token = meta('_csrf'), header = meta('_csrf_header');
    if (token && header) { headers[header] = token; }

    var ctrl = window.AbortController ? new AbortController() : null;
    var timer = ctrl ? window.setTimeout(function () { ctrl.abort(); }, timeout) : null;

    function fail(err, status) {
      if (timer) { window.clearTimeout(timer); }
      btn.removeAttribute('aria-busy');
      pill.classList.remove('gl-pill--error');
      void pill.offsetWidth; /* restart the shake animation */
      pill.classList.add('gl-pill--error');
      announce(pill, btn.getAttribute('data-error-text'));
      fire(pill, 'pill:error', { url: url, method: method, status: status || 0, error: err });
    }

    fetch(url, {
      method: method,
      headers: headers,
      credentials: 'same-origin',
      signal: ctrl ? ctrl.signal : undefined
    }).then(function (res) {
      if (!res.ok) { return fail(new Error('HTTP ' + res.status), res.status); }
      if (timer) { window.clearTimeout(timer); }
      detail.status = res.status;
      detail.response = res;
      btn.removeAttribute('aria-busy');
      fire(pill, 'pill:closed', detail);
      if (remove) { leave(pill); }
    }, function (err) {
      fail(err);
    });
  }

  document.addEventListener('animationend', function (e) {
    if (e.animationName === 'gl-pill-in' && e.target.classList) {
      e.target.classList.remove('gl-pill--enter');
    }
  });

  document.addEventListener('click', function (e) {
    var t = e.target;
    var btn = t && t.closest ? t.closest('[data-gl-pill-close]') : null;
    if (!btn) { return; }
    e.preventDefault();
    closePill(btn);
  });
})();
'''
}
