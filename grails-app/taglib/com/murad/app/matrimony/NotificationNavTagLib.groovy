/*
 * grails-app/taglib/NotificationNavTagLib.groovy
 *
 * Glassmorphic notification dropdown for a navbar (Grails 6 / GSP).
 * CSS + JS are embedded in this taglib and emitted once per request,
 * so no asset-pipeline wiring is needed.
 *
 * ---------------------------------------------------------------------------
 * USAGE (inside your navbar <ul>):
 *
 *   <ntf:dropdown id="notifMenu" count="3" title="Notifications"
 *                 allController="notification" allAction="index">
 *
 *       <%-- normal link:  /u/$slot/notification/show?id=1  (or /notification/show?id=1) --%>
 *       <ntf:item controller="notification" action="show" params="[id: 1]"
 *                 label="New comment on Invoice #42" description="Priya replied to you"
 *                 time="2m" unread="true"/>
 *
 *       <%-- ajax link: fetch() on click, HTML injected into #detailPane --%>
 *       <ntf:item controller="notification" action="detail" params="[id: 2]"
 *                 isAjax="true" ajaxTarget="#detailPane"
 *                 label="Backup finished" time="1h"/>
 *
 *       <%-- dynamic list --%>
 *       <g:each in="${notifications}" var="n">
 *           <ntf:item controller="notification" action="show" params="[id: n.id]"
 *                     label="${n.title}" description="${n.summary}" unread="${!n.read}"/>
 *       </g:each>
 *   </ntf:dropdown>
 *
 * <ntf:dropdown> attributes
 *   id, count (defaults to number of unread items), title, label (aria-label of the bell),
 *   icon (CSS class for an icon font, e.g. "bi bi-bell"; default is an inline SVG bell),
 *   emptyText, align ("end" default | "start"), tag ("li" default | "div"), class, nonce,
 *   allController / allAction / allParams / allLabel / allIsAjax / allAjaxTarget (footer link)
 *
 * <ntf:item> attributes
 *   controller, action, params (Map -> query string), isAjax (true|false), ajaxTarget (CSS selector),
 *   label, description, time, unread (true|false), icon (CSS class). The tag body is used as the
 *   description when "description" is not given.
 *
 * URL format
 *   request attribute "currentSlot" present -> {ctx}/u/{slot}/{controller}/{action}?query
 *   otherwise                               -> {ctx}/{controller}/{action}?query
 *
 * AJAX mode (isAjax="true")
 *   Click -> fetch(url, X-Requested-With: XMLHttpRequest). Events bubble from the item:
 *     ntf:loading  ntf:success {data, json, response, url}  ntf:error {error, url}
 *   If ajaxTarget is set and the response is HTML, it is injected into that element.
 *   Modified clicks (ctrl/cmd/shift/middle) fall through to the normal href.
 *
 * JS API:  NotificationNav.setCount(rootElOrId, n)  |  .open(el)  |  .close(el)
 * ---------------------------------------------------------------------------
 */

class NotificationNavTagLib {

  static namespace = 'ntf'
  static defaultEncodeAs = [taglib: 'none']

  private static final String ASSETS_FLAG = 'ntf.assets.rendered'
  private static final String SEQ_FLAG = 'ntf.seq'

  private static final String ICON_BELL = '<svg class="ntf__bell" viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M6 8a6 6 0 1 1 12 0c0 7 3 8 3 8H3s3-1 3-8"/><path d="M10.3 20a1.9 1.9 0 0 0 3.4 0"/></svg>'
  private static final String ICON_ITEM = '<svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true" focusable="false"><path d="M21 12a8 8 0 0 1-11.6 7.1L4 20l1-4.6A8 8 0 1 1 21 12z"/></svg>'

  // ------------------------------------------------------------------ tags

  /** Emits the embedded CSS + JS (once per request). Called automatically by dropdown/item. */
  Closure assets = { Map attrs ->
    renderAssets(attrs)
  }

  /** The navbar item: bell trigger + glass panel. */
  Closure dropdown = { Map attrs, Closure body ->
    renderAssets(attrs)

    String id = attrs.id ? esc(attrs.id) : nextId()
    String tag = 'div'.equalsIgnoreCase(attrs.tag?.toString()) ? 'div' : 'li'
    String label = esc(attrs.label ?: msg('ntf.label', 'Notifications'))
    String title = esc(attrs.title ?: msg('ntf.title', 'Notifications'))
    String emptyText = esc(attrs.emptyText ?: msg('ntf.empty', 'You are all caught up.'))
    String align = 'start'.equalsIgnoreCase(attrs.align?.toString()) ? 'start' : 'end'
    String extra = attrs['class'] ? ' ' + esc(attrs['class']) : ''

    String content = body()?.toString()?.trim() ?: ''
    int count = attrs.count != null ? toInt(attrs.count) : countOccurrences(content, 'data-unread="true"')

    StringBuilder h = new StringBuilder()
    h.append("<${tag} class=\"ntf${count > 0 ? ' has-unread' : ''}${extra}\" id=\"${id}\" data-ntf")
    h.append(" data-ntf-count=\"${count}\" data-ntf-label=\"${label}\" data-ntf-align=\"${align}\">")

    // trigger
    h.append("<button type=\"button\" class=\"ntf__trigger\" id=\"${id}-trigger\" data-ntf-trigger")
    h.append(" aria-haspopup=\"true\" aria-expanded=\"false\" aria-controls=\"${id}-panel\"")
    h.append(" aria-label=\"${label}${count > 0 ? ' (' + count + ')' : ''}\">")
    h.append(attrs.icon ? "<i class=\"${esc(attrs.icon)}\" aria-hidden=\"true\"></i>" : ICON_BELL)
    h.append("<span class=\"ntf__badge\" data-ntf-badge aria-hidden=\"true\"${count > 0 ? '' : ' hidden'}>${count > 99 ? '99+' : count}</span>")
    h.append('</button>')

    // panel
    h.append("<div class=\"ntf__panel\" id=\"${id}-panel\" role=\"region\" aria-label=\"${title}\">")
    h.append('<span class="ntf__probe" aria-hidden="true"></span>')
    h.append("<div class=\"ntf__head\"><span class=\"ntf__title-h\">${title}</span>")
    h.append("<span class=\"ntf__chip\" data-ntf-chip${count > 0 ? '' : ' hidden'}>${count}</span></div>")
    h.append("<ul class=\"ntf__list\" role=\"menu\" aria-labelledby=\"${id}-trigger\">")
    if (content) {
      h.append(content)
    } else {
      h.append("<li class=\"ntf__empty\" role=\"none\">${emptyText}</li>")
    }
    h.append('</ul>')

    if (attrs.allController || attrs.allAction) {
      String allLabel = esc(attrs.allLabel ?: msg('ntf.all', 'View all notifications'))
      h.append('<div class="ntf__foot"><a role="menuitem" class="ntf__all" data-ntf-item')
      h.append(" href=\"${esc(buildUri(attrs.allController, attrs.allAction, attrs.allParams))}\"")
      h.append(ajaxAttrs(attrs.allIsAjax, attrs.allAjaxTarget))
      h.append(">${allLabel}</a></div>")
    }

    h.append('</div>')
    h.append("</${tag}>")
    out << h.toString()
  }

  /** One dropdown entry. Requires controller (action optional). */
  Closure item = { Map attrs, Closure body ->
    renderAssets(attrs)

    String url = esc(buildUri(attrs.controller, attrs.action, attrs.params))
    boolean unread = bool(attrs.unread)
    String bodyText = body()?.toString()?.trim() ?: ''
    String description = attrs.description != null ? esc(attrs.description) : bodyText

    StringBuilder h = new StringBuilder()
    h.append('<li class="ntf__li" role="none">')
    h.append("<a role=\"menuitem\" class=\"ntf__item${unread ? ' is-unread' : ''}\" href=\"${url}\" data-ntf-item data-unread=\"${unread}\"")
    h.append(ajaxAttrs(attrs.isAjax, attrs.ajaxTarget))
    h.append('>')
    h.append('<span class="ntf__icon" aria-hidden="true">')
    h.append(attrs.icon ? "<i class=\"${esc(attrs.icon)}\"></i>" : ICON_ITEM)
    h.append('</span><span class="ntf__body">')
    if (attrs.label) h.append("<span class=\"ntf__title\">${esc(attrs.label)}</span>")
    if (description) h.append("<span class=\"ntf__desc\">${description}</span>")
    h.append('</span><span class="ntf__meta">')
    if (attrs.time) h.append("<span class=\"ntf__time\">${esc(attrs.time)}</span>")
    if (unread) h.append('<span class="ntf__dot" aria-label="Unread"></span>')
    h.append('</span></a></li>')
    out << h.toString()
  }

  // --------------------------------------------------------------- helpers

  private String ajaxAttrs(def isAjax, def target) {
    if (!bool(isAjax)) return ''
    String s = ' data-ntf-ajax="true"'
    if (target) s += " data-ntf-target=\"${esc(target)}\""
    s
  }

  /** /u/$slot/$controller/$action?query when request attr "currentSlot" exists, else /$controller/$action?query */
  private String buildUri(def controller, def action, def query) {
    String ctx = request.contextPath ?: ''
    def slot = request.getAttribute('currentSlot')

    List<String> segs = []
    if (slot != null && slot.toString().trim()) {
      segs << 'u'
      segs << slot.toString().trim()
    }
    if (controller?.toString()?.trim()) segs << controller.toString().trim()
    if (action?.toString()?.trim()) segs << action.toString().trim()

    StringBuilder sb = new StringBuilder(ctx)
    sb.append('/').append(segs.collect { encode(it) }.join('/'))
    String qs = buildQuery(query)
    if (qs) sb.append('?').append(qs)
    sb.toString()
  }

  private static String buildQuery(def query) {
    if (!(query instanceof Map)) return ''
    List<String> pairs = []
    ((Map) query).each { k, v ->
      if (k == null || v == null) return
      List values = (v instanceof Collection || v instanceof Object[]) ? (v as List) : [v]
      values.each { one ->
        if (one != null) pairs << (encode(k) + '=' + encode(one))
      }
    }
    pairs.join('&')
  }

  private void renderAssets(Map attrs) {
    if (request.getAttribute(ASSETS_FLAG)) return
    request.setAttribute(ASSETS_FLAG, Boolean.TRUE)
    def nonce = attrs?.nonce ?: request.getAttribute('cspNonce')
    String n = nonce ? " nonce=\"${esc(nonce)}\"" : ''
    out << "<style${n}>" << CSS << '</style>'
    out << "<script${n}>" << JS << '</script>'
  }

  private String nextId() {
    int seq = (request.getAttribute(SEQ_FLAG) ?: 0) as int
    seq++
    request.setAttribute(SEQ_FLAG, seq)
    "ntf-${seq}".toString()
  }

  private String msg(String code, String fallback) {
    try {
      return g.message(code: code, default: fallback)?.toString() ?: fallback
    } catch (Exception ignored) {
      return fallback
    }
  }

  private static String encode(Object v) {
    URLEncoder.encode(v.toString(), 'UTF-8').replace('+', '%20')
  }

  private static String esc(Object v) {
    if (v == null) return ''
    v.toString().replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;').replace('"', '&quot;').replace("'", '&#39;')
  }

  private static boolean bool(Object v) {
    v != null && v.toString().trim().toBoolean()
  }

  private static int toInt(Object v) {
    String s = v?.toString()?.trim()
    s && s.isInteger() ? Math.max(0, s.toInteger()) : 0
  }

  private static int countOccurrences(String haystack, String needle) {
    int count = 0, idx = 0
    while ((idx = haystack.indexOf(needle, idx)) >= 0) {
      count++
      idx += needle.length()
    }
    count
  }

  // ------------------------------------------------------------------- CSS

  private static final String CSS = '''
.ntf{--ntf-accent:#5b7cfa;--ntf-accent-2:#a35cff;--ntf-fg:#0f172a;--ntf-fg-soft:rgba(15,23,42,.64);
--ntf-glass:rgba(255,255,255,.42);--ntf-glass-hi:rgba(255,255,255,.7);--ntf-panel:rgba(255,255,255,.56);
--ntf-item:rgba(255,255,255,.34);--ntf-line:rgba(255,255,255,.62);--ntf-line-soft:rgba(15,23,42,.09);
--ntf-fallback:rgba(247,249,255,.97);--ntf-shadow:0 12px 32px rgba(31,38,135,.18),0 2px 8px rgba(31,38,135,.08);
--ntf-inner:inset 0 1px 0 rgba(255,255,255,.6);--ntf-blur:18px;--ntf-sat:180%;--ntf-radius:20px;--ntf-ease:cubic-bezier(.2,.8,.2,1);
position:relative;display:inline-flex;align-items:center;list-style:none;margin:0;padding:0;color:var(--ntf-fg);
font:inherit;-webkit-text-size-adjust:100%;text-size-adjust:100%}
@media (prefers-color-scheme:dark){.ntf{--ntf-fg:#eef2ff;--ntf-fg-soft:rgba(226,232,255,.68);--ntf-glass:rgba(30,36,64,.42);
--ntf-glass-hi:rgba(60,70,120,.5);--ntf-panel:rgba(18,22,44,.58);--ntf-item:rgba(255,255,255,.07);--ntf-line:rgba(255,255,255,.16);
--ntf-line-soft:rgba(255,255,255,.1);--ntf-fallback:rgba(20,24,46,.97);--ntf-shadow:0 14px 36px rgba(0,0,0,.5),0 2px 8px rgba(0,0,0,.3);
--ntf-inner:inset 0 1px 0 rgba(255,255,255,.12)}}
[data-theme="dark"] .ntf,[data-bs-theme="dark"] .ntf,.ntf[data-theme="dark"]{--ntf-fg:#eef2ff;--ntf-fg-soft:rgba(226,232,255,.68);
--ntf-glass:rgba(30,36,64,.42);--ntf-glass-hi:rgba(60,70,120,.5);--ntf-panel:rgba(18,22,44,.58);--ntf-item:rgba(255,255,255,.07);
--ntf-line:rgba(255,255,255,.16);--ntf-line-soft:rgba(255,255,255,.1);--ntf-fallback:rgba(20,24,46,.97);
--ntf-shadow:0 14px 36px rgba(0,0,0,.5),0 2px 8px rgba(0,0,0,.3);--ntf-inner:inset 0 1px 0 rgba(255,255,255,.12)}
.ntf *,.ntf *::before,.ntf *::after{box-sizing:border-box}

.ntf__trigger{position:relative;display:inline-grid;place-items:center;width:2.75rem;height:2.75rem;padding:0;margin:0;
border:1px solid var(--ntf-line);border-radius:999px;color:inherit;font:inherit;line-height:1;
background:var(--ntf-glass);-webkit-backdrop-filter:blur(var(--ntf-blur)) saturate(var(--ntf-sat));
backdrop-filter:blur(var(--ntf-blur)) saturate(var(--ntf-sat));box-shadow:var(--ntf-shadow),var(--ntf-inner);
cursor:pointer;-webkit-appearance:none;appearance:none;-webkit-tap-highlight-color:transparent;touch-action:manipulation;
transition:background .2s,transform .2s var(--ntf-ease),box-shadow .2s}
.ntf__trigger:hover,.ntf.is-open .ntf__trigger{background:var(--ntf-glass-hi)}
.ntf__trigger:active{transform:scale(.93)}
.ntf__trigger:focus-visible,.ntf__item:focus-visible,.ntf__all:focus-visible{outline:2px solid var(--ntf-accent);outline-offset:2px}
.ntf__trigger i{font-size:1.25rem;line-height:1}
.ntf__bell{transform-origin:50% 12%}
.ntf.is-open .ntf__bell{animation:ntf-ring .7s var(--ntf-ease)}
@keyframes ntf-ring{0%{transform:rotate(0)}20%{transform:rotate(14deg)}40%{transform:rotate(-12deg)}60%{transform:rotate(7deg)}80%{transform:rotate(-4deg)}100%{transform:rotate(0)}}

.ntf__badge{position:absolute;top:-.2rem;right:-.2rem;min-width:1.25rem;height:1.25rem;padding:0 .35rem;display:inline-flex;
align-items:center;justify-content:center;border-radius:999px;font-size:.68rem;font-weight:700;line-height:1;color:#fff;
background:linear-gradient(135deg,var(--ntf-accent),var(--ntf-accent-2));box-shadow:0 2px 8px rgba(91,124,250,.55),0 0 0 2px var(--ntf-line)}
.ntf__badge[hidden],.ntf__chip[hidden]{display:none}

.ntf__probe{position:fixed;left:0;top:0;width:0;height:0;overflow:hidden;visibility:hidden;pointer-events:none}
.ntf__panel{position:fixed;z-index:1080;top:var(--ntf-top,4rem);left:.75rem;right:.75rem;width:auto;
max-height:70vh;max-height:min(70dvh,34rem);display:flex;flex-direction:column;overflow:hidden;
border:1px solid var(--ntf-line);border-radius:var(--ntf-radius);color:var(--ntf-fg);
background:var(--ntf-panel);-webkit-backdrop-filter:blur(calc(var(--ntf-blur) + 8px)) saturate(var(--ntf-sat));
backdrop-filter:blur(calc(var(--ntf-blur) + 8px)) saturate(var(--ntf-sat));box-shadow:var(--ntf-shadow),var(--ntf-inner);
opacity:0;visibility:hidden;pointer-events:none;transform:translateY(-8px) scale(.97);transform-origin:top right;
padding-bottom:env(safe-area-inset-bottom,0);
transition:opacity .18s ease,transform .24s var(--ntf-ease),visibility 0s linear .24s}
.ntf.is-open .ntf__panel{opacity:1;visibility:visible;pointer-events:auto;transform:none;transition-delay:0s}
html:not(.ntf-js) .ntf:hover .ntf__panel,html:not(.ntf-js) .ntf:focus-within .ntf__panel{opacity:1;visibility:visible;pointer-events:auto;transform:none;transition-delay:0s}
@media (min-width:40em){.ntf__panel{left:auto;right:1rem;width:24rem}}

.ntf__head{display:flex;align-items:center;justify-content:space-between;gap:.5rem;padding:.95rem 1.1rem .6rem;
font-size:.98rem;font-weight:650;letter-spacing:.005em}
.ntf__chip{display:inline-flex;align-items:center;justify-content:center;min-width:1.5rem;height:1.5rem;padding:0 .5rem;
border-radius:999px;font-size:.75rem;font-weight:650;color:var(--ntf-fg);background:var(--ntf-item);border:1px solid var(--ntf-line)}

.ntf__list{list-style:none;margin:0;padding:.25rem .5rem .5rem;display:grid;gap:.3rem;overflow-y:auto;
-webkit-overflow-scrolling:touch;overscroll-behavior:contain;touch-action:pan-y;scrollbar-width:thin;
scrollbar-color:var(--ntf-line) transparent}
.ntf__li{margin:0;padding:0;list-style:none}
.ntf__item{position:relative;display:flex;align-items:center;gap:.8rem;min-height:3.6rem;padding:.65rem .8rem;
border:1px solid transparent;border-radius:14px;color:inherit;text-decoration:none;background:var(--ntf-item);
-webkit-tap-highlight-color:transparent;touch-action:manipulation;
transition:background .18s,border-color .18s,transform .18s var(--ntf-ease),opacity .2s}
@media (hover:hover){.ntf__item:hover{background:var(--ntf-glass-hi);border-color:var(--ntf-line);transform:translateX(2px)}}
.ntf__item:active{transform:scale(.985);background:var(--ntf-glass-hi)}
.ntf__icon{flex:none;display:grid;place-items:center;width:2.25rem;height:2.25rem;border-radius:12px;color:var(--ntf-accent);
background:var(--ntf-glass);border:1px solid var(--ntf-line);box-shadow:var(--ntf-inner)}
.ntf__body{flex:1 1 auto;min-width:0;display:grid;gap:.1rem}
.ntf__title{font-size:.92rem;font-weight:600;line-height:1.3;overflow:hidden;text-overflow:ellipsis;white-space:nowrap}
.ntf__desc{font-size:.82rem;line-height:1.35;color:var(--ntf-fg-soft);display:-webkit-box;-webkit-line-clamp:2;
-webkit-box-orient:vertical;overflow:hidden}
.ntf__meta{flex:none;display:grid;justify-items:end;gap:.35rem}
.ntf__time{font-size:.72rem;color:var(--ntf-fg-soft);white-space:nowrap}
.ntf__dot{width:.55rem;height:.55rem;border-radius:50%;background:linear-gradient(135deg,var(--ntf-accent),var(--ntf-accent-2));
box-shadow:0 0 0 3px rgba(91,124,250,.22)}
.ntf__item.is-unread .ntf__title{font-weight:700}
.ntf__item.is-loading{opacity:.65;pointer-events:none}
.ntf__item.is-loading .ntf__dot{animation:ntf-pulse .9s ease-in-out infinite}
.ntf__item.is-error{border-color:#ef4444;box-shadow:0 0 0 3px rgba(239,68,68,.18)}
@keyframes ntf-pulse{50%{transform:scale(1.6);opacity:.5}}

.ntf__empty{padding:1.6rem 1rem;text-align:center;font-size:.9rem;color:var(--ntf-fg-soft);list-style:none}
.ntf__foot{padding:.4rem .5rem .55rem;border-top:1px solid var(--ntf-line-soft)}
.ntf__all{display:flex;align-items:center;justify-content:center;min-height:2.75rem;border-radius:12px;font-size:.88rem;
font-weight:600;color:var(--ntf-accent);text-decoration:none;-webkit-tap-highlight-color:transparent;touch-action:manipulation;
transition:background .18s}
.ntf__all:hover,.ntf__all:active{background:var(--ntf-item)}

@supports not ((-webkit-backdrop-filter:blur(1px)) or (backdrop-filter:blur(1px))){
.ntf__trigger,.ntf__panel{background:var(--ntf-fallback)}}
@media (prefers-reduced-transparency:reduce){
.ntf__trigger,.ntf__panel{background:var(--ntf-fallback);-webkit-backdrop-filter:none;backdrop-filter:none}}
@media (prefers-reduced-motion:reduce){
.ntf *,.ntf *::before,.ntf *::after{animation:none!important;transition-duration:.01ms!important;transition-delay:0s!important}}
@media (forced-colors:active){.ntf__trigger,.ntf__panel,.ntf__item{border:1px solid CanvasText}}
'''

  // -------------------------------------------------------------------- JS

  private static final String JS = '''
(function (w, d) {
  "use strict";
  if (w.NotificationNav) { return; }
  d.documentElement.classList.add("ntf-js");

  var DELAY = 200;
  var modality = "mouse";
  var openRoot = null;
  var raf = 0;

  function rootOf(el) { return el && el.closest ? el.closest("[data-ntf]") : null; }
  function q(root, sel) { return root.querySelector(sel); }
  function isMouse(e) { return e.pointerType === "mouse" || e.pointerType === "pen"; }

  function fire(el, name, detail) {
    var ev;
    try { ev = new CustomEvent(name, { bubbles: true, detail: detail || {} }); }
    catch (err) { ev = d.createEvent("CustomEvent"); ev.initCustomEvent(name, true, false, detail || {}); }
    el.dispatchEvent(ev);
  }

  function place(root) {
    var trig = q(root, "[data-ntf-trigger]");
    var panel = q(root, ".ntf__panel");
    var probe = q(root, ".ntf__probe");
    if (!trig || !panel) { return; }
    var vw = d.documentElement.clientWidth;
    var vh = d.documentElement.clientHeight;
    var gap = 12;
    var tr = trig.getBoundingClientRect();
    // a backdrop-filter ancestor (glass navbar) re-bases position:fixed; the probe reveals that origin
    var origin = probe ? probe.getBoundingClientRect() : { left: 0, top: 0 };
    var small = vw < 640;
    var width = small ? vw - gap * 2 : Math.min(384, vw - gap * 2);
    var left;
    if (small) { left = gap; }
    else if (root.getAttribute("data-ntf-align") === "start") { left = Math.min(Math.max(tr.left, gap), vw - width - gap); }
    else { left = Math.min(Math.max(tr.right - width, gap), vw - width - gap); }
    var top = tr.bottom + 10;
    var maxH = Math.max(160, Math.min(vh - top - gap, 560));
    panel.style.width = width + "px";
    panel.style.left = (left - origin.left) + "px";
    panel.style.right = "auto";
    panel.style.top = (top - origin.top) + "px";
    panel.style.maxHeight = maxH + "px";
    panel.style.transformOrigin = Math.round(tr.left + tr.width / 2 - left) + "px 0";
  }

  function open(root) {
    if (!root) { return; }
    clearTimeout(root._ntfT);
    if (openRoot && openRoot !== root) { close(openRoot); }
    openRoot = root;
    place(root);
    if (!root.classList.contains("is-open")) {
      root.classList.add("is-open");
      var t = q(root, "[data-ntf-trigger]");
      if (t) { t.setAttribute("aria-expanded", "true"); }
      fire(root, "ntf:open");
    }
  }

  function close(root, restoreFocus) {
    if (!root) { return; }
    clearTimeout(root._ntfT);
    if (root.classList.contains("is-open")) {
      root.classList.remove("is-open");
      var t = q(root, "[data-ntf-trigger]");
      if (t) {
        t.setAttribute("aria-expanded", "false");
        if (restoreFocus) { t.focus(); }
      }
      fire(root, "ntf:close");
    }
    if (openRoot === root) { openRoot = null; }
  }

  function schedule(root) {
    clearTimeout(root._ntfT);
    root._ntfT = setTimeout(function () {
      if (modality === "keyboard" && root.contains(d.activeElement)) { return; }
      close(root);
    }, DELAY);
  }

  function setCount(root, n) {
    if (typeof root === "string") { root = d.getElementById(root); }
    if (!root) { return; }
    n = Math.max(0, parseInt(n, 10) || 0);
    var badge = q(root, "[data-ntf-badge]");
    var chip = q(root, "[data-ntf-chip]");
    var trig = q(root, "[data-ntf-trigger]");
    var label = root.getAttribute("data-ntf-label") || "Notifications";
    if (badge) { badge.textContent = n > 99 ? "99+" : String(n); badge.hidden = n === 0; }
    if (chip) { chip.textContent = String(n); chip.hidden = n === 0; }
    if (trig) { trig.setAttribute("aria-label", n ? label + " (" + n + ")" : label); }
    root.setAttribute("data-ntf-count", String(n));
    root.classList.toggle("has-unread", n > 0);
  }

  function markRead(a, root) {
    if (a.getAttribute("data-unread") !== "true") { return; }
    a.setAttribute("data-unread", "false");
    a.classList.remove("is-unread");
    var dot = q(a, ".ntf__dot");
    if (dot && dot.parentNode) { dot.parentNode.removeChild(dot); }
    setCount(root, (parseInt(root.getAttribute("data-ntf-count"), 10) || 0) - 1);
  }

  function ajax(a, root) {
    var url = a.href;
    var targetSel = a.getAttribute("data-ntf-target");
    var ctl = w.AbortController ? new AbortController() : null;
    if (root._ntfCtl && root._ntfCtl.abort) { root._ntfCtl.abort(); }
    root._ntfCtl = ctl;

    a.classList.remove("is-error");
    a.classList.add("is-loading");
    a.setAttribute("aria-busy", "true");
    fire(a, "ntf:loading", { url: url });

    var opts = {
      method: "GET",
      credentials: "same-origin",
      headers: {
        "X-Requested-With": "XMLHttpRequest",
        "Accept": "text/html, application/json;q=0.9, */*;q=0.8"
      }
    };
    if (ctl) { opts.signal = ctl.signal; }

    w.fetch(url, opts).then(function (res) {
      if (!res.ok) { throw new Error("HTTP " + res.status); }
      var type = res.headers.get("Content-Type") || "";
      var isJson = type.indexOf("json") > -1;
      return (isJson ? res.json() : res.text()).then(function (data) {
        return { data: data, json: isJson, response: res };
      });
    }).then(function (r) {
      a.classList.remove("is-loading");
      a.removeAttribute("aria-busy");
      if (targetSel && !r.json) {
        var target = d.querySelector(targetSel);
        if (target) { target.innerHTML = r.data; }
      }
      markRead(a, root);
      fire(a, "ntf:success", { url: url, data: r.data, json: r.json, response: r.response });
    }).catch(function (err) {
      a.classList.remove("is-loading");
      a.removeAttribute("aria-busy");
      if (err && err.name === "AbortError") { return; }
      a.classList.add("is-error");
      setTimeout(function () { a.classList.remove("is-error"); }, 2500);
      fire(a, "ntf:error", { url: url, error: err });
    });
  }

  // ---- modality tracking + outside tap/click closes -----------------------
  d.addEventListener("pointerdown", function (e) {
    modality = e.pointerType === "touch" ? "touch" : "mouse";
    if (openRoot && !openRoot.contains(e.target)) { close(openRoot); }
  }, true);

  // ---- hover (mouse / pen only; touch uses tap) ---------------------------
  d.addEventListener("pointerover", function (e) {
    if (!isMouse(e)) { return; }
    var root = rootOf(e.target);
    if (root && !(e.relatedTarget && root.contains(e.relatedTarget))) { open(root); }
  });
  d.addEventListener("pointerout", function (e) {
    if (!isMouse(e)) { return; }
    var root = rootOf(e.target);
    if (root && !(e.relatedTarget && root.contains(e.relatedTarget))) { schedule(root); }
  });

  // ---- focus (keyboard focus opens; tap focus is ignored) -----------------
  d.addEventListener("focusin", function (e) {
    var root = rootOf(e.target);
    if (root && modality === "keyboard") { open(root); }
  });
  d.addEventListener("focusout", function (e) {
    var root = rootOf(e.target);
    if (root && e.relatedTarget && !root.contains(e.relatedTarget)) { close(root); }
  });

  // ---- click / tap --------------------------------------------------------
  d.addEventListener("click", function (e) {
    var el = e.target;
    if (!el || !el.closest) { return; }

    var trig = el.closest("[data-ntf-trigger]");
    if (trig) {
      var r = rootOf(trig);
      if (e.detail === 0 || modality !== "mouse") {
        if (r.classList.contains("is-open")) { close(r); } else { open(r); }
      } else {
        open(r);
      }
      return;
    }

    var a = el.closest("[data-ntf-item]");
    if (!a) { return; }
    var root = rootOf(a);
    var plain = e.button === 0 && !e.metaKey && !e.ctrlKey && !e.shiftKey && !e.altKey && !a.target;
    if (a.getAttribute("data-ntf-ajax") === "true" && plain && w.fetch) {
      e.preventDefault();
      ajax(a, root);
    }
    if (root) { close(root); }
  });

  // ---- keyboard -----------------------------------------------------------
  d.addEventListener("keydown", function (e) {
    modality = "keyboard";
    var root = rootOf(e.target) || openRoot;
    if (!root) { return; }
    var items = Array.prototype.slice.call(root.querySelectorAll("[data-ntf-item]"));
    var idx = items.indexOf(d.activeElement);
    var isTrigger = e.target && e.target.hasAttribute && e.target.hasAttribute("data-ntf-trigger");

    if (e.key === "Escape" && root.classList.contains("is-open")) {
      e.preventDefault();
      close(root, true);
    } else if (e.key === "ArrowDown") {
      if (!items.length) { return; }
      e.preventDefault();
      if (isTrigger) { open(root); }
      items[(idx + 1) % items.length].focus();
    } else if (e.key === "ArrowUp" && idx > -1) {
      e.preventDefault();
      items[(idx - 1 + items.length) % items.length].focus();
    } else if (e.key === "Home" && idx > -1) {
      e.preventDefault();
      items[0].focus();
    } else if (e.key === "End" && idx > -1) {
      e.preventDefault();
      items[items.length - 1].focus();
    }
  });

  // ---- keep the panel anchored while open --------------------------------
  function reposition(e) {
    if (!openRoot) { return; }
    if (e && e.target && e.target.nodeType === 1 && openRoot.contains(e.target)) { return; }
    cancelAnimationFrame(raf);
    raf = requestAnimationFrame(function () { if (openRoot) { place(openRoot); } });
  }
  w.addEventListener("resize", reposition);
  w.addEventListener("orientationchange", reposition);
  w.addEventListener("scroll", reposition, true);

  w.NotificationNav = {
    open: function (el) { open(typeof el === "string" ? d.getElementById(el) : el); },
    close: function (el) { close(typeof el === "string" ? d.getElementById(el) : el); },
    setCount: setCount
  };
})(window, document);
'''
}
