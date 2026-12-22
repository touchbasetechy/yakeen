// While the chat panel is open, Up/Down scroll only the message list and never the page.
(function () {
  'use strict';

  var STEP = 60;   // px per key press

  // Input types where Up/Down mean something to the control itself (text cursor, number step,
  // slider...). Checkboxes, radios and buttons are NOT in this list: Up/Down do nothing useful
  // there, so we take the key (otherwise the page would scroll when e.g. the "Show Icons"
  // toggle has focus).
  var OWN_ARROWS = /^(text|search|email|url|tel|password|number|date|datetime-local|month|week|time|range)$/i;

  function usesArrowsItself(t) {
    if (!t || t.nodeType !== 1) return false;
    if (t.isContentEditable) return true;
    var tag = t.tagName;
    if (tag === 'TEXTAREA' || tag === 'SELECT') return true;
    if (tag === 'INPUT') return OWN_ARROWS.test(t.type || 'text');
    return false;
  }

  function init() {
    var panel = document.getElementById('glassChatPanel');
    var list = document.getElementById('messageList');
    if (!panel || !list) return;

    // Stops mouse wheel and touch scrolling from carrying on to the page
    list.style.overscrollBehavior = 'contain';

    document.addEventListener('keydown', function (e) {
      if (e.key !== 'ArrowUp' && e.key !== 'ArrowDown') return;
      if (!panel.classList.contains('open')) return;
      if (e.ctrlKey || e.altKey || e.metaKey || e.shiftKey) return;

      // Real target, even inside shadow DOM (e.g. the emoji picker's search box),
      // where e.target is only the host element.
      var path = e.composedPath ? e.composedPath() : [];
      var t = path[0] || e.target;

      // While a message is being typed, arrows move the text cursor.
      if (t && t.id === 'chatMessage') {
        if (t.value !== '') return;
      } else if (usesArrowsItself(t)) {
        return;                                   // other text fields / selects keep their behaviour
      }

      // Always cancel, so the page stays put at the first and last message
      e.preventDefault();
      list.scrollTop += e.key === 'ArrowDown' ? STEP : -STEP;
    }, true);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
