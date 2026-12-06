package com.murad.app.matrimony

/**
 * <glass:noData caption="Contact Details"/>
 * <glass:noData caption="Hobbies" message="Nothing added yet."/>
 * <glass:noData caption="Education" icon="graduation-cap"/>
 * <glass:noData caption="Profile" icon="far fa-user"/>
 *
 * Glassmorphic "no data" card. CSS is emitted once per request.
 * Requires Font Awesome to be loaded by the layout.
 * Cards slide in one after another (staggered per request).
 */
class GlassNoDataPillTagLib {

  static namespace = 'glass'

  private static final String ASSETS_FLAG = 'yk.noData.assetsRendered'
  private static final String DEFAULT_ICON = 'info'
  private static final String COUNT_FLAG = 'yk.noData.count'
  private static final BigDecimal STAGGER = 0.1 // seconds between cards

  private static final String STYLE = '''<style>
.yk-nodata {
  /* Tokens come from SimpleGlassTableTagLib (--gt-*) when present; the values after the comma are standalone fallbacks. */
  --yk-bg:        var(--gt-background, rgba(58,111,255,0.12));
  --yk-border:    var(--gt-border, rgba(167,139,250,0.40));
  --yk-shine:     var(--gt-shine, rgba(103,232,249,0.55));
  --yk-blur:      var(--gt-blur, 24px);
  --yk-radius:    var(--gt-radius, 20px);
  --yk-text:      var(--gt-text, #f4f7ff);
  --yk-muted:     var(--gt-muted, rgba(196,210,255,0.78));
  --yk-head-text: var(--gt-head-text, rgba(210,220,255,0.96));
  position: relative;
  display: flex;
  align-items: center;
  gap: 14px;
  width: 100%;
  max-width: 100%;
  margin: 16px 0;
  padding: 20px 24px;
  box-sizing: border-box;
  border-radius: var(--yk-radius);
  color: var(--yk-text);
  background: rgba(13, 18, 48, 0.85); /* fallback: no backdrop-filter support */
  background: var(--yk-bg);
  border: 1px solid var(--yk-border);
  -webkit-box-shadow: 0 0 0 .5px rgba(167,139,250,.22) inset, 0 1px 0 var(--yk-shine) inset, 0 28px 80px rgba(0,0,0,.45), 0 4px 24px rgba(58,111,255,.28), 0 0 70px rgba(168,85,247,.22);
  box-shadow: 0 0 0 .5px rgba(167,139,250,.22) inset, 0 1px 0 var(--yk-shine) inset, 0 28px 80px rgba(0,0,0,.45), 0 4px 24px rgba(58,111,255,.28), 0 0 70px rgba(168,85,247,.22);
  -webkit-backdrop-filter: blur(var(--yk-blur)) saturate(200%) brightness(1.08);
  backdrop-filter: blur(var(--yk-blur)) saturate(200%) brightness(1.08);
  -webkit-font-smoothing: antialiased;
  overflow: hidden;
  -webkit-animation: yk-nodata-in 0.45s cubic-bezier(0.22, 1, 0.36, 1) both;
  animation: yk-nodata-in 0.45s cubic-bezier(0.22, 1, 0.36, 1) both;
}
.yk-nodata::before {
  content: ''; position: absolute; top: 0; left: 6%; right: 6%; height: 2px;
  background: linear-gradient(90deg, transparent, rgba(180,195,255,1) 30%, rgba(103,240,255,1) 50%, rgba(255,130,200,1) 70%, transparent);
  pointer-events: none; z-index: 1;
}
.yk-nodata::after {
  content: ''; position: absolute; top: 0; right: 0; bottom: 0; left: 0; border-radius: var(--yk-radius);
  background: radial-gradient(ellipse 90% 50% at 50% 0%, rgba(168,85,247,.20), transparent 65%);
  pointer-events: none;
}
.yk-nodata__icon {
  position: relative; z-index: 2;
  flex: 0 0 auto;
  display: -webkit-box;
  display: flex;
  align-items: center;
  justify-content: center;
  width: 30px; height: 30px; border-radius: 8px;
  background: rgba(58,111,255,.18);
  border: 1px solid rgba(190,170,255,.50);
  color: rgba(215,225,255,.95);
  font-size: 11px;
  box-shadow: 0 1px 6px rgba(0,0,0,.30);
  -webkit-animation: yk-nodata-pop 0.55s ease-in-out both;
  animation: yk-nodata-pop 0.55s ease-in-out both;
}
.yk-nodata__icon i { line-height: 1; margin: 0; padding: 0; color: inherit; }
.yk-nodata__body { position: relative; z-index: 2; min-width: 0; }
.yk-nodata__title {
  margin: 0;
  font-family: 'DM Mono', monospace; font-size: 10.5px; font-weight: 600;
  letter-spacing: .22em; text-transform: uppercase; line-height: 1.4;
  color: var(--yk-head-text);
}
.yk-nodata__text {
  margin: 4px 0 0;
  font-size: 13.5px; font-weight: 500;
  color: var(--yk-muted);
}
@supports not ((backdrop-filter: blur(1px)) or (-webkit-backdrop-filter: blur(1px))) {
  .yk-nodata { background: rgba(13, 18, 48, 0.85); }
}
@-webkit-keyframes yk-nodata-in { from { opacity: 0; -webkit-transform: translateX(48px); } to { opacity: 1; -webkit-transform: translateX(0); } }
@keyframes yk-nodata-in { from { opacity: 0; transform: translateX(48px); } to { opacity: 1; transform: translateX(0); } }
@-webkit-keyframes yk-nodata-pop { 0% { -webkit-transform: scale(1); } 35% { -webkit-transform: scale(1.25); } 70% { -webkit-transform: scale(0.85); } 100% { -webkit-transform: scale(1); } }
@keyframes yk-nodata-pop { 0% { transform: scale(1); } 35% { transform: scale(1.25); } 70% { transform: scale(0.85); } 100% { transform: scale(1); } }
@media (max-width: 575.98px) { .yk-nodata { padding: 16px 14px; } }
@media (max-width: 480px) { .yk-nodata { flex-direction: column; text-align: center; } }
@media (prefers-reduced-motion: reduce) {
  .yk-nodata, .yk-nodata__icon { -webkit-animation: none; animation: none; }
}
</style>
'''

  /**
   * @attr caption REQUIRED card heading
   * @attr message optional text, defaults to "No data is available"
   * @attr icon optional Font Awesome icon: bare name ("info", "user") or full classes ("far fa-user"); defaults to "info"
   */
  Closure noData = { Map attrs ->
    if (!request.getAttribute(ASSETS_FLAG)) {
      out << STYLE
      request.setAttribute(ASSETS_FLAG, true)
    }

    int index = (request.getAttribute(COUNT_FLAG) ?: 0) as int
    request.setAttribute(COUNT_FLAG, index + 1)
    String delay = (index * STAGGER).toString()
    String iconDelay = (index * STAGGER + 0.3).toString() // after the card has slid in

    // "info" -> "fas fa-info"; "fa-user" -> "fas fa-user"; a full class string ("far fa-user") is used as is
    String icon = (attrs.icon ?: DEFAULT_ICON).toString().trim()
    String iconClass = (icon.contains(' ') ? icon : icon.startsWith('fa-') ? "fas ${icon}" : "fas fa-${icon}").encodeAsHTML()

    String caption = (attrs.caption ?: '').toString().encodeAsHTML()
    String message = (attrs.message ?: 'No data is available').toString().encodeAsHTML()

    out << """<section class="yk-nodata" role="status" aria-live="polite" style="-webkit-animation-delay:${delay}s;animation-delay:${delay}s">
  <span class="yk-nodata__icon" aria-hidden="true" style="-webkit-animation-delay:${iconDelay}s;animation-delay:${iconDelay}s"><i class="${iconClass}"></i></span>
  <div class="yk-nodata__body">
    <h3 class="yk-nodata__title">${caption}</h3>
    <p class="yk-nodata__text">${message}</p>
  </div>
</section>
"""
  }
}
