package com.murad.app.matrimony.table

import grails.gsp.TagLib
import groovy.json.JsonOutput

/**
 * SimpleGlassTableTagLib  -  minimal cosmic glass table for Grails 6
 * Namespace : glass      Tag : <glass:simpleTable>
 *
 * Same look as GlassTableTagLib (same gt-* classes and tokens). All CSS and JS are embedded
 * here; the CSS is emitted automatically ONCE per request, so no <glass:tableStyles/> is needed.
 *
 * Features: back + home buttons (slot-aware), caption, search, click-to-sort headers,
 *           row count footer, empty state, hasBorder, `data` + `fields` rows or a hand-written body.
 *
 *  <glass:simpleTable
 *      cols        = "ID, Name, Age"          REQUIRED  comma-separated headers
 *      [id]                                   table id (auto generated when missing)
 *      [caption]                              toolbar caption (raw HTML allowed)
 *      [captionStyle]                         inline style for the caption
 *      [marginTop]                            space above the table: a CSS length ("24px", "1.5rem")
 *                                             or a bare number (16 -> 16px). Default: none
 *      [searchable = "true"]                  false hides the search box
 *      [rowCount   = "true"]                  false hides the footer count
 *      [emptyText  = "No records found"]
 *      [hasBorder  = "true"]                  false removes every border + shadow
 *      [isHeaderVertical = "false"]           true -> headers run DOWN the left side (one row per
 *                                             column, each record becomes a value column).
 *                                             With `data` + `fields` the table is built vertically
 *                                             on the SERVER (no JS needed). With a hand-written
 *                                             body it is transposed in the browser. Sorting is off
 *                                             in this mode; search filters the field rows.
 *
 *      [data] [fields] [idField = "id"]       List<Map|bean>, e.g. fields="id,first_name,age"
 *                                             (firstName <-> first_name lookup is tolerant)
 *      [badgeFields]                          names from `fields` whose values render as glass pills,
 *                                             e.g. badgeFields="SmokingHabit, DrinkingHabit"
 *      [badgeColors]                          value:variant pairs, e.g. "yes:danger, no:success"
 *                                             variants: success danger warning info violet neutral
 *                                             (unlisted values use violet; matching ignores case)
 *
 *      [homeController] [homeAction] [homeParams] [homeIcon] [homeTooltip]
 *      [backController] [backAction] [backParams] [backIcon] [backTooltip]
 *  >
 *    optional hand-written rows:  <tr data-row-id="1"><td>..</td></tr>
 *  </glass:simpleTable>
 *
 * Slot-aware URLs: currentSlot request attribute -> /u/$slot/$controller/$action?params,
 *                  otherwise /$controller/$action?params.
 *
 * Background expected on the layout body: radial gradients over #0d1230.
 */
@TagLib
@SuppressWarnings(['unused'])
class SimpleGlassTableTagLib {

  static namespace = 'glass'

  private static final String STYLES_FLAG = 'glass.simpleTable.stylesEmitted'

  // ── Slot-aware links ─────────────────────────────────────────────────────

  private String resolveCurrentSlot() {
    String slot = request?.getAttribute('currentSlot')?.toString()?.trim()
    return slot ?: null
  }

  private static String encodeSegment(String value) {
    return URLEncoder.encode(value, 'UTF-8').replace('+', '%20')
  }

  private String applySlot(String url) {
    String slot = resolveCurrentSlot()
    if (!slot || !url || !url.startsWith('/') || url.startsWith('//')) {
      return url
    }
    String ctx = request?.contextPath ?: ''
    String path = (ctx && url.startsWith(ctx)) ? url.substring(ctx.length()) : url
    String prefix = '/u/' + encodeSegment(slot)
    if (path == prefix || path.startsWith(prefix + '/') || path.startsWith(prefix + '?')) {
      return url
    }
    return ctx + prefix + path
  }

  private String buildLink(Map linkAttrs) {
    try {
      return applySlot(g.createLink(linkAttrs).toString())
    } catch (ignored) {
      return '#'
    }
  }

  private String navUrl(def controller, def action, def params) {
    if (!controller || !action) {
      return ''
    }
    Map lm = [controller: controller, action: action]
    if (params instanceof Map && params) {
      lm.params = params
    }
    return buildLink(lm)
  }

  // ── Data rows ────────────────────────────────────────────────────────────

  private static String cellText(Object v) {
    if (v == null) {
      return ''
    }
    if (v instanceof BigDecimal) {
      BigDecimal bd = (BigDecimal) v
      if (bd.scale() > 0) {
        bd = bd.stripTrailingZeros()
      }
      if (bd.scale() < 0) {
        bd = bd.setScale(0)
      }
      return bd.toPlainString()
    }
    return v.toString()
  }

  private Object readProp(Object item, String name) {
    if (item == null || name == null) {
      return null
    }
    if (item instanceof Map) {
      Map m = (Map) item
      if (m.containsKey(name)) {
        return m.get(name)
      }
      String snake = name.replaceAll(/([a-z0-9])([A-Z])/, '$1_$2').toLowerCase()
      if (m.containsKey(snake)) {
        return m.get(snake)
      }
      String camel = name.replaceAll(/_([a-zA-Z0-9])/) { all, c -> c.toUpperCase() }
      return m.get(camel)
    }
    try {
      return item."${name}"
    } catch (MissingPropertyException ignored) {
      return null
    }
  }

  private static Collection toItems(def data) {
    if (data == null) {
      return null
    }
    return data instanceof Map ? [data] : (data instanceof Iterable ? ((Iterable) data).collect() : null)
  }

  private static List<String> parseFields(def raw) {
    return (raw ?: '').toString().split(',').collect { it.trim() }.findAll { it }
  }

  private static final Set<String> BADGE_VARIANTS = ['success', 'danger', 'warning', 'info', 'violet', 'neutral'] as Set

  private static Set<String> parseBadgeFields(def raw) {
    return parseFields(raw).collect { it.toLowerCase() } as Set
  }

  private static Map<String, String> parseBadgeColors(def raw) {
    Map<String, String> colors = [:]
    (raw ?: '').toString().split(',').each { String pair ->
      int i = pair.lastIndexOf(':')
      if (i > 0) {
        String variant = pair.substring(i + 1).trim().toLowerCase()
        if (variant in BADGE_VARIANTS) {
          colors[pair.substring(0, i).trim().toLowerCase()] = variant
        }
      }
    }
    return colors
  }

  /** Cell HTML: a glass pill when `field` is listed in badgeFields, otherwise escaped text. */
  private String renderCell(String field, Object value, Set<String> badgeFields, Map<String, String> badgeColors) {
    String text = cellText(value)
    if (!text || !field || !badgeFields.contains(field.toLowerCase())) {
      return text.encodeAsHTML()
    }
    String variant = badgeColors[text.trim().toLowerCase()] ?: 'violet'
    return '<span class="gt-badge gt-badge-' + variant + '">' + text.encodeAsHTML() + '</span>'
  }

  private String renderDataRows(Map attrs) {
    def data = attrs.data
    if (data == null) {
      return ''
    }
    Collection items = toItems(data)
    if (items == null) {
      return '<!-- glass:simpleTable: "data" must be a List of Maps or beans -->'
    }
    List<String> fields = parseFields(attrs.fields)
    if (!fields) {
      return '<!-- glass:simpleTable: "fields" is required when "data" is used -->'
    }
    String idField = (attrs.idField ?: 'id').toString()
    Set<String> badgeFields = parseBadgeFields(attrs.badgeFields)
    Map<String, String> badgeColors = parseBadgeColors(attrs.badgeColors)
    StringBuilder sb = new StringBuilder()
    items.each { item ->
      Object id = readProp(item, idField)
      sb << '<tr data-row-id="' << (id == null ? '' : cellText(id).encodeAsHTML()) << '">'
      fields.each { f ->
        sb << '<td>' << renderCell(f, readProp(item, f), badgeFields, badgeColors) << '</td>'
      }
      sb << '</tr>'
    }
    return sb.toString()
  }

  /**
   * Server-side vertical layout: one <tr> per column header, one <td> per record.
   * Used when isHeaderVertical=true AND `data` is supplied, so no JS is needed to transpose.
   */
  private String renderVerticalRows(Map attrs, List<String> cols) {
    Collection items = toItems(attrs.data)
    if (items == null) {
      return '<!-- glass:simpleTable: "data" must be a List of Maps or beans -->'
    }
    List<String> fields = parseFields(attrs.fields)
    if (!fields) {
      return '<!-- glass:simpleTable: "fields" is required when "data" is used -->'
    }
    if (!items) {
      return ''
    }
    String idField = (attrs.idField ?: 'id').toString()
    List<Object> ids = items.collect { readProp(it, idField) }
    Set<String> badgeFields = parseBadgeFields(attrs.badgeFields)
    Map<String, String> badgeColors = parseBadgeColors(attrs.badgeColors)
    StringBuilder sb = new StringBuilder()
    cols.eachWithIndex { String col, int ci ->
      String field = ci < fields.size() ? fields[ci] : null
      sb << '<tr><th class="gt-vhead" scope="row">' << col.encodeAsHTML() << '</th>'
      items.eachWithIndex { item, int ri ->
        Object id = ids[ri]
        sb << '<td data-row-id="' << (id == null ? '' : cellText(id).encodeAsHTML()) << '">'
        sb << renderCell(field, readProp(item, field), badgeFields, badgeColors) << '</td>'
      }
      sb << '</tr>'
    }
    return sb.toString()
  }

  // ── The tag ──────────────────────────────────────────────────────────────

  def simpleTable = { attrs, body ->
    if (request.getAttribute(STYLES_FLAG) == null) {
      request.setAttribute(STYLES_FLAG, true)
      out << STYLES
    }

    String tableId = (attrs.id ?: "gt-${UUID.randomUUID().toString().take(8)}").toString()
    List<String> cols = (attrs.cols ?: '').toString().split(',').collect { it.trim() }
    def caption = attrs.caption
    String captionStyle = (attrs.captionStyle ?: '').toString()
    boolean searchable = attrs.searchable?.toString() != 'false'
    boolean showCount = attrs.rowCount?.toString() != 'false'
    String emptyText = (attrs.emptyText ?: 'No records found').toString()
    boolean hasBorder = attrs.hasBorder?.toString()?.trim()?.toLowerCase() == 'false' ? false : true
    boolean isHeaderVertical = attrs.isHeaderVertical?.toString()?.trim()?.toLowerCase() == 'true'
    // data + fields -> build the vertical table on the server; otherwise the browser transposes it
    boolean serverVertical = isHeaderVertical && attrs.data != null

    // marginTop: "24px" / "1.5rem" as given; a bare number such as 16 or "16" becomes 16px
    String marginTop = (attrs.marginTop ?: '').toString().trim()
    if (marginTop ==~ /^\d+(\.\d+)?$/) {
      marginTop += 'px'
    }
    String marginStyle = marginTop ? ' style="margin-top:' + marginTop.encodeAsHTML() + '"' : ''

    String homeUrl = navUrl(attrs.homeController, attrs.homeAction, attrs.homeParams)
    String homeIcon = (attrs.homeIcon ?: 'fa-solid fa-house').toString()
    String homeTooltip = (attrs.homeTooltip ?: 'Go back to main page').toString()
    String backUrl = navUrl(attrs.backController, attrs.backAction, attrs.backParams)
    String backIcon = (attrs.backIcon ?: 'fa-solid fa-chevron-left').toString()
    String backTooltip = (attrs.backTooltip ?: 'Go to previous page').toString()

    out << '<div class="gt-wrapper' + (hasBorder ? '' : ' gt-no-border') + '"' + marginStyle + '>'

    if (caption || searchable || homeUrl || backUrl) {
      out << '<div class="gt-toolbar"><div class="gt-toolbar-left">'
      if (backUrl) {
        out << '<a href="' + backUrl.encodeAsHTML() + '" class="gt-nav-btn" title="' + backTooltip.encodeAsHTML() + '"><i class="' + backIcon.encodeAsHTML() + '"></i></a>'
      }
      if (homeUrl) {
        out << '<a href="' + homeUrl.encodeAsHTML() + '" class="gt-nav-btn" title="' + homeTooltip.encodeAsHTML() + '"><i class="' + homeIcon.encodeAsHTML() + '"></i></a>'
      }
      if (caption) {
        String styleAttr = captionStyle ? ' style="' + captionStyle.encodeAsHTML() + '"' : ''
        out << '<span class="gt-caption"' + styleAttr + '>' + caption + '</span>'
      }
      out << '</div>'
      if (searchable) {
        out << '<div class="gt-search-wrap"><i class="fa-solid fa-magnifying-glass"></i>'
        out << '<input class="gt-search-input" type="search" placeholder="Search\u2026" data-gt-search="' + tableId.encodeAsHTML() + '" autocomplete="off"/></div>'
      }
      out << '</div>'
    }

    if (serverVertical) {
      out << '<div class="gt-scroll"><table class="gt-table gt-vertical" id="' + tableId.encodeAsHTML() + '"><tbody>'
      out << renderVerticalRows(attrs, cols)
      out << '</tbody></table>'
    } else {
      out << '<div class="gt-scroll"><table class="gt-table" id="' + tableId.encodeAsHTML() + '"><thead><tr>'
      cols.each { col ->
        out << '<th><span class="gt-th-inner">' + col.encodeAsHTML() + '<span class="gt-sort-icon"><span></span><span></span></span></span></th>'
      }
      out << '</tr></thead><tbody>' + renderDataRows(attrs) + (body ? body() : '') + '</tbody></table>'
    }
    out << '<div class="gt-empty" id="' + tableId.encodeAsHTML() + '-empty"><i class="fa-solid fa-magnifying-glass"></i>' + emptyText.encodeAsHTML() + '</div>'
    out << '</div>'

    if (showCount) {
      out << '<div class="gt-footer"><span id="' + tableId.encodeAsHTML() + '-count"></span></div>'
    }
    out << '</div>'

    out << '<script>(function () {var tbl = document.getElementById(' + JsonOutput.toJson(tableId).replace('</', '<\\/') + ');var VERTICAL = ' + (isHeaderVertical ? 'true' : 'false') + ';var PREBUILT = ' + (serverVertical ? 'true' : 'false') + ';' + SCRIPT_BODY + '</script>'
  }

  // ── Embedded JS (per table) ──────────────────────────────────────────────
  private static final String SCRIPT_BODY = '''
    if (!tbl) return;

    // isHeaderVertical: when the server did not already build it, turn header cells into a
    // left column, one row per column of data
    if (VERTICAL && !PREBUILT) {
      var heads = Array.from(tbl.querySelectorAll("thead th")).map(function (h) { return h.textContent.trim(); });
      var recs  = Array.from(tbl.querySelectorAll("tbody tr"));
      if (!recs.length) heads = [];
      var vbody = document.createElement("tbody");
      heads.forEach(function (label, ci) {
        var tr = document.createElement("tr");
        var th = document.createElement("th");
        th.className = "gt-vhead";
        th.setAttribute("scope", "row");
        th.textContent = label;
        tr.appendChild(th);
        recs.forEach(function (rec) {
          var td = document.createElement("td");
          if (rec.cells[ci]) td.innerHTML = rec.cells[ci].innerHTML;
          if (rec.hasAttribute("data-row-id")) td.setAttribute("data-row-id", rec.getAttribute("data-row-id"));
          tr.appendChild(td);
        });
        vbody.appendChild(tr);
      });
      tbl.querySelector("tbody").replaceWith(vbody);
      var oldHead = tbl.querySelector("thead");
      if (oldHead) oldHead.remove();
    }
    if (VERTICAL) tbl.classList.add("gt-vertical");

    var unit = VERTICAL ? " fields" : " rows";
    var empty = document.getElementById(tbl.id + "-empty");
    var cnt   = document.getElementById(tbl.id + "-count");
    var srch  = document.querySelector('[data-gt-search="' + tbl.id + '"]');

    function updateState() {
      var visible = tbl.querySelectorAll("tbody tr:not(.gt-hidden)").length;
      var total   = tbl.querySelectorAll("tbody tr").length;
      if (cnt)   cnt.textContent = visible === 0 ? "0" + unit : visible + " of " + total + unit;
      if (empty) empty.style.display = visible === 0 ? "block" : "none";
    }

    var sortState = { col: -1, asc: true };
    function applySort() {
      if (sortState.col < 0) return;
      var ci = sortState.col, asc = sortState.asc;
      var tbody = tbl.querySelector("tbody");
      var rows = Array.from(tbody.querySelectorAll("tr"));
      rows.sort(function (a, b) {
        var av = (a.cells[ci] ? a.cells[ci].innerText : "").trim().toLowerCase();
        var bv = (b.cells[ci] ? b.cells[ci].innerText : "").trim().toLowerCase();
        var an = parseFloat(av.replace(/,/g, "")), bn = parseFloat(bv.replace(/,/g, ""));
        if (!isNaN(an) && !isNaN(bn)) return asc ? an - bn : bn - an;
        return asc ? av.localeCompare(bv) : bv.localeCompare(av);
      });
      rows.forEach(function (r) { tbody.appendChild(r); });
    }

    tbl.querySelectorAll("thead th").forEach(function (th, ci) {
      th.addEventListener("click", function () {
        var asc = sortState.col === ci ? !sortState.asc : true;
        sortState = { col: ci, asc: asc };
        tbl.querySelectorAll("thead th").forEach(function (h) {
          h.classList.remove("gt-sorted", "gt-sorted-asc", "gt-sorted-desc");
        });
        th.classList.add("gt-sorted", asc ? "gt-sorted-asc" : "gt-sorted-desc");
        applySort();
        updateState();
      });
    });

    function applyFilter() {
      var q = srch ? srch.value.toLowerCase().trim() : "";
      tbl.querySelectorAll("tbody tr").forEach(function (r) {
        r.classList.toggle("gt-hidden", q !== "" && !r.innerText.toLowerCase().includes(q));
      });
      updateState();
    }
    if (srch) srch.addEventListener("input", applyFilter);

    tbl.querySelectorAll("tbody tr").forEach(function (r, i) {
      r.style.animationDelay = (i * 45) + "ms";
    });
    updateState();
  })();
  '''

  // ── Embedded CSS (emitted once per request) ──────────────────────────────
  private static final String STYLES = '''<style>
  :root, .gt-wrapper {
    --gt-background:        rgba(58,111,255,0.12);
    --gt-border:    rgba(167,139,250,0.40);
    --gt-shine:     rgba(103,232,249,0.55);
    --gt-head-background:   rgba(168,85,247,0.22);
    --gt-row-hover: rgba(96,165,250,0.20);
    --gt-stripe:    rgba(167,139,250,0.08);
    --gt-blur:      24px;
    --gt-radius:    20px;
    --gt-text:      #f4f7ff;
    --gt-muted:     rgba(196,210,255,0.78);
    --gt-head-text: rgba(210,220,255,0.96);
    --gt-violet:    #b79bff;
  }
  .gt-wrapper {
    position: relative;
    border-radius: var(--gt-radius);
    background: var(--gt-background);
    backdrop-filter: blur(var(--gt-blur)) saturate(200%) brightness(1.08);
    -webkit-backdrop-filter: blur(var(--gt-blur)) saturate(200%) brightness(1.08);
    border: 1px solid var(--gt-border) !important;
    box-shadow:
      0 0 0 .5px rgba(167,139,250,.22) inset,
      0 1px 0 var(--gt-shine) inset,
      0 28px 80px rgba(0,0,0,.45),
      0 4px 24px  rgba(58,111,255,.28),
      0 0  70px   rgba(168,85,247,.22);
    overflow: hidden;
    --bs-table-border-color: transparent;
  }
  .gt-wrapper.gt-no-border { border: none !important; box-shadow: none !important; outline: none !important; }
  .gt-wrapper.gt-no-border::before { display: none !important; }
  .gt-wrapper.gt-no-border .gt-scroll,
  .gt-wrapper.gt-no-border .gt-table,
  .gt-wrapper.gt-no-border .gt-table thead,
  .gt-wrapper.gt-no-border .gt-table tbody,
  .gt-wrapper.gt-no-border .gt-table tr,
  .gt-wrapper.gt-no-border .gt-table th,
  .gt-wrapper.gt-no-border .gt-table td,
  .gt-wrapper.gt-no-border .gt-table thead tr th,
  .gt-wrapper.gt-no-border .gt-table tbody td,
  .gt-wrapper.gt-no-border .gt-table tbody tr:last-child td,
  .gt-wrapper.gt-no-border .gt-footer {
    border: none !important; box-shadow: none !important; outline: none !important;
  }
  .gt-wrapper::before {
    content: ''; position: absolute; top: 0; left: 6%; right: 6%; height: 2px;
    background: linear-gradient(90deg, transparent, rgba(180,195,255,1) 30%, rgba(103,240,255,1) 50%, rgba(255,130,200,1) 70%, transparent);
    pointer-events: none; z-index: 1;
  }
  .gt-wrapper::after {
    content: ''; position: absolute; inset: 0; border-radius: var(--gt-radius);
    background: radial-gradient(ellipse 90% 50% at 50% 0%, rgba(168,85,247,.20), transparent 65%);
    pointer-events: none;
  }
  .gt-wrapper .gt-toolbar {
    position: relative; z-index: 2; padding: 20px 24px 0;
    display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px;
  }
  .gt-toolbar-left { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
  @media (max-width: 575.98px) { .gt-wrapper .gt-toolbar { padding-left: 14px; padding-right: 14px; } }

  .gt-nav-btn {
    --gt-accent: 205,190,255;
    --gt-edge: rgb(var(--gt-accent));
    display: inline-flex; align-items: center; justify-content: center;
    width: 30px; height: 30px; border-radius: 8px; flex-shrink: 0;
    background: rgba(58,111,255,.18);
    border: 1px solid rgba(190,170,255,.50) !important;
    color: rgba(215,225,255,.95) !important;
    font-size: 11px; cursor: pointer; text-decoration: none !important; outline: none;
    transition: background .2s, border-color .2s, color .2s, transform .12s, box-shadow .2s;
    box-shadow: 0 1px 6px rgba(0,0,0,.30);
  }
  .gt-nav-btn i { padding: 0; margin: 0; color: inherit; transition: color .2s, filter .2s; }
  .gt-nav-btn:hover, .gt-nav-btn:focus, .gt-nav-btn:focus-visible {
    background: rgba(var(--gt-accent), .26);
    border-color: var(--gt-edge) !important;
    color: var(--gt-edge) !important;
    transform: translateY(-1px);
    box-shadow: 0 4px 18px rgba(var(--gt-accent), .55), 0 0 0 1px rgba(var(--gt-accent), .32) inset;
  }
  .gt-nav-btn:hover i, .gt-nav-btn:focus i, .gt-nav-btn:focus-visible i {
    color: var(--gt-edge) !important;
    filter: drop-shadow(0 0 4px rgba(var(--gt-accent), 1)) drop-shadow(0 0 9px rgba(var(--gt-accent), .7));
  }
  .gt-nav-btn:focus-visible { outline: 2px solid var(--gt-edge); outline-offset: 2px; }
  .gt-nav-btn:active {
    background: rgba(var(--gt-accent), .42);
    border-color: var(--gt-edge) !important;
    color: var(--gt-edge) !important;
    transform: translateY(0) scale(.92);
    box-shadow: 0 0 20px rgba(var(--gt-accent), .8), 0 0 0 1px rgba(var(--gt-accent), .55) inset;
  }
  .gt-nav-btn:active i {
    color: var(--gt-edge) !important;
    filter: drop-shadow(0 0 5px rgba(var(--gt-accent), 1)) drop-shadow(0 0 12px rgba(var(--gt-accent), .9));
  }
  @media (prefers-reduced-motion: reduce) {
    .gt-nav-btn { transition: none; }
    .gt-nav-btn:hover, .gt-nav-btn:focus, .gt-nav-btn:active { transform: none; }
  }

  .gt-wrapper .gt-caption {
    font-family: 'DM Mono', monospace; font-size: 10.5px; font-weight: 600;
    letter-spacing: .22em; text-transform: uppercase; color: var(--gt-head-text);
    display: flex; align-items: center;
  }
  .gt-wrapper .gt-search-wrap { position: relative; min-width: 230px; }
  .gt-wrapper .gt-search-wrap i {
    position: absolute; left: 12px; top: 50%; transform: translateY(-50%);
    color: var(--gt-muted); font-size: 11px; pointer-events: none; padding: 0; margin: 0;
  }
  .gt-wrapper .gt-search-input {
    width: 100%;
    padding: 9px 14px 9px 34px !important;
    background: rgba(58,111,255,.16) !important;
    border: 1px solid rgba(190,170,255,.42) !important;
    border-bottom: 1px solid rgba(190,170,255,.42) !important;
    border-radius: 10px !important;
    color: var(--gt-text) !important;
    font-family: 'DM Sans', sans-serif; font-size: 12.5px; font-weight: 500;
    outline: none !important; box-shadow: none !important;
    transition: border-color .25s, box-shadow .25s, background .25s;
  }
  .gt-wrapper .gt-search-input::placeholder { color: var(--gt-muted); }
  .gt-wrapper .gt-search-input:focus {
    background: rgba(96,165,250,.22) !important;
    border-color: rgba(200,180,255,.95) !important;
    border-bottom-color: rgba(200,180,255,.95) !important;
    box-shadow: 0 0 0 3px rgba(167,139,250,.30) !important;
  }

  .gt-wrapper .gt-scroll {
    overflow-x: auto; padding: 14px 2px 2px;
    scrollbar-width: thin; scrollbar-color: rgba(190,170,255,.40) transparent;
  }
  .gt-wrapper .gt-scroll::-webkit-scrollbar { height: 5px; }
  .gt-wrapper .gt-scroll::-webkit-scrollbar-track { background: transparent; }
  .gt-wrapper .gt-scroll::-webkit-scrollbar-thumb { background: rgba(190,170,255,.40); border-radius: 99px; }
  .gt-wrapper .gt-table {
    width: 100%; border-collapse: separate; border-spacing: 0;
    font-size: 13.5px; font-weight: 500; color: var(--gt-text);
    --bs-table-background: transparent;
    --bs-table-striped-background: transparent;
    --bs-table-hover-background: transparent;
    --bs-table-accent-background: transparent;
    --bs-table-border-color: transparent;
    --bs-table-color: var(--gt-text);
    margin-bottom: 0; border: none !important; border-color: transparent !important;
    -webkit-font-smoothing: antialiased;
  }
  .gt-wrapper .gt-table th,
  .gt-wrapper .gt-table td { border-color: transparent !important; }
  .gt-wrapper .gt-table thead,
  .gt-wrapper .gt-table thead tr,
  .gt-wrapper .gt-table thead tr th {
    background: rgba(168,85,247,0.22) !important;
    background-color: rgba(168,85,247,0.22) !important;
    color: rgba(210,220,255,0.96) !important;
    --bs-table-background: rgba(168,85,247,0.22);
    --bs-table-accent-background: rgba(168,85,247,0.22);
    --bs-table-hover-background: rgba(168,85,247,0.22);
    --bs-table-color: rgba(210,220,255,0.96);
    --bs-table-border-color: transparent;
  }
  .gt-wrapper .gt-table thead tr th {
    padding: 12px 18px; font-size: 10.5px; font-weight: 700;
    letter-spacing: .14em; text-transform: uppercase; white-space: nowrap;
    border-bottom: 1px solid rgba(190,170,255,.38) !important;
    border-top: none !important; border-left: none !important; border-right: none !important;
    cursor: pointer; user-select: none;
    transition: background-color .2s, color .2s;
    position: relative; z-index: 2;
  }
  .gt-wrapper .gt-table thead tr th:first-child { padding-left: 28px; }
  .gt-wrapper .gt-table thead tr th:last-child  { padding-right: 28px; }
  .gt-wrapper .gt-table thead tr th:hover {
    background: rgba(96,165,250,0.32) !important;
    background-color: rgba(96,165,250,0.32) !important;
    color: #ffffff !important;
  }
  .gt-wrapper.gt-no-border .gt-table thead tr th { border-bottom: none !important; }
  .gt-wrapper .gt-th-inner { display: inline-flex; align-items: center; gap: 6px; }
  .gt-wrapper .gt-sort-icon { display: inline-flex; flex-direction: column; gap: 2.5px; opacity: .55; transition: opacity .2s; }
  .gt-wrapper .gt-sort-icon span { display: block; width: 5px; height: 1.5px; background: currentColor; border-radius: 1px; transition: background .2s; }
  .gt-wrapper .gt-sort-icon span:first-child { width: 7px; }
  .gt-wrapper .gt-table th.gt-sorted .gt-sort-icon { opacity: 1; }
  .gt-wrapper .gt-table th.gt-sorted-asc  .gt-sort-icon span:last-child  { background: var(--gt-violet); }
  .gt-wrapper .gt-table th.gt-sorted-desc .gt-sort-icon span:first-child { background: var(--gt-violet); }

  .gt-wrapper .gt-table tbody tr {
    transition: background .15s; animation: gtRowIn .35s ease both; background: transparent;
    --bs-table-background: transparent; --bs-table-color: var(--gt-text);
  }
  .gt-wrapper .gt-table tbody tr:nth-child(even) td { background-color: var(--gt-stripe); }
  .gt-wrapper .gt-table tbody tr:hover td { background-color: var(--gt-row-hover) !important; color: #ffffff !important; }
  .gt-wrapper .gt-table tbody tr.gt-hidden { display: none; }
  .gt-wrapper .gt-table tbody td {
    padding: 13px 18px; border-bottom: 1px solid rgba(190,170,255,.18);
    border-top: none !important; border-left: none !important; border-right: none !important;
    vertical-align: middle; white-space: nowrap; color: var(--gt-text); background: transparent; font-weight: 500;
  }
  .gt-wrapper .gt-table tbody td:first-child { padding-left: 28px; }
  .gt-wrapper .gt-table tbody td:last-child  { padding-right: 28px; }
  .gt-wrapper .gt-table tbody tr:last-child td { border-bottom: none; }
  .gt-wrapper .gt-table tbody td a,
  .gt-wrapper .gt-table tbody td a:hover,
  .gt-wrapper .gt-table tbody td a:visited { color: inherit; text-decoration: none; }

  /* ── isHeaderVertical: headers as the left column ── */
  .gt-wrapper .gt-table.gt-vertical tbody th.gt-vhead {
    background: rgba(168,85,247,0.22) !important;
    background-color: rgba(168,85,247,0.22) !important;
    color: rgba(210,220,255,0.96) !important;
    padding: 13px 18px 13px 28px; width: 1%;
    font-size: 10.5px; font-weight: 700;
    letter-spacing: .14em; text-transform: uppercase; white-space: nowrap; text-align: left;
    border-top: none !important; border-left: none !important;
    border-right: 1px solid rgba(190,170,255,.38) !important;
    border-bottom: 1px solid rgba(190,170,255,.18) !important;
    transition: background-color .2s, color .2s;
  }
  .gt-wrapper .gt-table.gt-vertical tbody tr:hover th.gt-vhead {
    background: rgba(96,165,250,0.32) !important;
    background-color: rgba(96,165,250,0.32) !important;
    color: #ffffff !important;
  }
  .gt-wrapper .gt-table.gt-vertical tbody tr:last-child th.gt-vhead { border-bottom: none !important; }
  .gt-wrapper .gt-table.gt-vertical tbody td:first-child { padding-left: 18px; }
  .gt-wrapper.gt-no-border .gt-table.gt-vertical tbody th.gt-vhead { border: none !important; }

  .gt-wrapper .gt-empty {
    padding: 56px 24px; text-align: center; color: var(--gt-muted);
    font-size: 13px; font-weight: 500; letter-spacing: .05em; display: none;
  }
  .gt-wrapper .gt-empty i {
    font-size: 26px; display: block; opacity: .6; color: var(--gt-violet); padding: 0; margin: 0 0 12px 0;
  }
  .gt-wrapper .gt-footer {
    position: relative; z-index: 2; padding: 12px 28px;
    border-top: 1px solid rgba(190,170,255,.28);
    display: flex; align-items: center; justify-content: flex-end;
    font-size: 11px; font-weight: 500; font-family: 'DM Mono', monospace;
    color: var(--gt-muted); letter-spacing: .05em; background: rgba(58,111,255,.10);
  }
  /* ── badges (badgeFields) ── */
  .gt-wrapper .gt-badge {
    --gt-badge: 183,155,255;
    display: inline-flex; align-items: center; vertical-align: middle;
    padding: 3px 11px; border-radius: 999px;
    font-size: 11px; font-weight: 600; letter-spacing: .05em; line-height: 1.5; white-space: nowrap;
    color: rgb(var(--gt-badge));
    background: rgba(var(--gt-badge), .16);
    border: 1px solid rgba(var(--gt-badge), .45);
    box-shadow: 0 0 12px rgba(var(--gt-badge), .18);
  }
  .gt-wrapper .gt-badge-success { --gt-badge: 74,222,128; }
  .gt-wrapper .gt-badge-danger  { --gt-badge: 248,113,113; }
  .gt-wrapper .gt-badge-warning { --gt-badge: 251,191,36; }
  .gt-wrapper .gt-badge-info    { --gt-badge: 103,232,249; }
  .gt-wrapper .gt-badge-neutral { --gt-badge: 196,210,255; }
  @keyframes gtRowIn { from{opacity:0;transform:translateY(6px)} to{opacity:1;transform:translateY(0)} }
  </style>'''
}
