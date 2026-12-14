//= require_self
(function () {
  'use strict';

  var cfg = window.CHAT_CFG || {};            // { wsUrl, openUrl, me }
  var me = String(cfg.me);
  var myName = '';
  var client = null, connected = false;
  var currentRoom = null, peer = null, roomSub = null;
  var seen = {}, lastDay = null;
  var typingSentAt = 0, stopTypingTimer = null, hideTypingTimer = null;

  // Multi-account: pages live under /u/<slot>/..., the session holds only the last login,
  // so every chat request carries ?slot=<n> and the server resolves the right person.
  var slotMatch = location.pathname.match(/^\/u\/(\d+)(\/|$)/);
  var slot = slotMatch ? slotMatch[1] : null;

  function withSlot(url) {
    if (slot === null) return url;
    return url + (url.indexOf('?') === -1 ? '?' : '&') + 'slot=' + encodeURIComponent(slot);
  }

  function $(id) {
    return document.getElementById(id);
  }

  function el(tag, cls) {
    var e = document.createElement(tag);
    if (cls) e.className = cls;
    return e;
  }

  function initials(n) {
    return (n || '?').split(/\s+/).map(function (p) {
      return p.charAt(0);
    }).join('').slice(0, 2).toUpperCase();
  }

  // ── connection ────────────────────────────────────────────────
  function connect() {
    client = new StompJs.Client({
      webSocketFactory: function () {
        return new SockJS(withSlot(cfg.wsUrl));
      },
      reconnectDelay: 5000,
      onConnect: function () {
        connected = true;
        roomSub = null;
        client.subscribe('/user/queue/chat.notify', function (f) {
          document.dispatchEvent(new CustomEvent('chat:notify', {detail: JSON.parse(f.body)}));
        });
        if (peer) openWith(peer.id, peer.name);   // re-sync history + resubscribe after reconnect
      },
      onWebSocketClose: function () {
        connected = false;
      },
      onStompError: function (f) {
        console.error('STOMP error', f.headers && f.headers.message);
      }
    });
    client.activate();
  }

  // ── rooms ─────────────────────────────────────────────────────
  function openWith(userId, name) {
    userId = String(userId);
    if (userId === me) return;
    peer = {id: userId, name: name || 'Member'};

    fetch(withSlot(cfg.openUrl + '/' + encodeURIComponent(userId)), {
      credentials: 'same-origin', headers: {'Accept': 'application/json'}
    }).then(function (r) {
      if (!r.ok) throw new Error('HTTP ' + r.status);
      return r.json();
    }).then(function (data) {
      currentRoom = data.roomId;
      resetMessages();
      setHeader(peer.name);
      data.messages.forEach(renderMessage);
      scrollBottom();
      if (connected) subscribeRoom(currentRoom);
    }).catch(function (e) {
      console.error('Could not open chat', e);
      setEmptyText('Could not open this chat.');
    });
  }

  function subscribeRoom(room) {
    if (roomSub) {
      roomSub.unsubscribe();
      roomSub = null;
    }
    roomSub = client.subscribe('/topic/chat.' + room, function (frame) {
      onEvent(JSON.parse(frame.body));
    });
  }

  function onEvent(ev) {
    switch (ev.eventType) {
      case 'MESSAGE':
        renderMessage(ev);
        scrollBottom();
        if (ev.sender !== me) hideTyping();
        break;
      case 'TYPING':
        if (ev.sender !== me) showTyping();
        break;
      case 'STOP_TYPING':
        if (ev.sender !== me) hideTyping();
        break;
    }
  }

  // ── rendering (textContent only -> no XSS) ────────────────────
  function resetMessages() {
    var list = $('messageList');
    Array.prototype.slice.call(list.children).forEach(function (c) {
      if (c.id !== 'chatEmptyState') list.removeChild(c);
    });
    seen = {};
    lastDay = null;
    setEmptyText('No messages yet — say hello!');
    var es = $('chatEmptyState');
    if (es) es.style.display = '';
  }

  function renderMessage(m) {
    if (m.id != null) {
      if (seen[m.id]) return;
      seen[m.id] = true;
    }
    if (window.hideChatEmptyState) window.hideChatEmptyState();

    var list = $('messageList');
    var d = new Date(m.timestamp);
    var day = d.toDateString();
    if (day !== lastDay) {
      lastDay = day;
      var div = el('div', 'date-divider'), s = el('span');
      s.textContent = d.toLocaleDateString(undefined, {weekday: 'short', day: 'numeric', month: 'short'});
      div.appendChild(s);
      list.appendChild(div);
    }

    var mine = m.sender === me;
    var name = mine ? myName : (peer ? peer.name : m.senderDisplayName);

    var row = el('div', 'msg-row' + (mine ? ' me' : ''));
    var av = el('div', 'msg-avatar');
    av.textContent = initials(name);
    av.style.background = 'linear-gradient(135deg,#667eea,#764ba2)';
    var wrap = el('div');
    var bubble = el('div', 'msg-bubble');
    bubble.textContent = m.content;
    var meta = el('div', 'msg-meta');
    meta.textContent = d.toLocaleTimeString(undefined, {hour: '2-digit', minute: '2-digit'});
    wrap.appendChild(bubble);
    wrap.appendChild(meta);
    row.appendChild(av);
    row.appendChild(wrap);
    list.appendChild(row);
  }

  function scrollBottom() {
    var l = $('messageList');
    l.scrollTop = l.scrollHeight;
  }

  function setEmptyText(t) {
    var p = document.querySelector('#chatEmptyState p');
    if (p) p.textContent = t;
  }

  function setHeader(name) {
    var h = document.querySelector('.chat-header-name');
    if (h && h.lastChild && h.lastChild.nodeType === 3) h.lastChild.textContent = ' Chat — ' + name;
  }

  function typingEl() {
    var t = $('chatTyping');
    if (t) return t;
    t = el('div', 'typing-indicator');
    t.id = 'chatTyping';
    t.style.display = 'none';
    t.innerHTML = '<div class="typing-dots"><span></span><span></span><span></span></div><span>typing…</span>';
    var bar = document.querySelector('.chat-input-bar');
    bar.parentNode.insertBefore(t, bar);
    return t;
  }

  function showTyping() {
    typingEl().style.display = 'flex';
    scrollBottom();
    clearTimeout(hideTypingTimer);
    hideTypingTimer = setTimeout(hideTyping, 4000);
  }

  function hideTyping() {
    typingEl().style.display = 'none';
  }

  // ── outbound ──────────────────────────────────────────────────
  function publish(dest, body) {
    if (client && connected) client.publish({destination: dest, body: JSON.stringify(body)});
  }

  function sendStopTyping() {
    if (currentRoom) publish('/app/chat.stopTyping', {roomId: currentRoom});
    typingSentAt = 0;
  }

  window.sendMessage = function () {
    var ta = $('chatMessage');
    var text = (ta.value || '').trim();
    if (!text) return;
    if (!currentRoom || !connected) {
      setEmptyText('Pick someone from the online bar to start chatting.');
      return;
    }
    publish('/app/chat.send', {roomId: currentRoom, content: text, messageType: 'TEXT'});
    sendStopTyping();
    window.clearChatInput();
  };

  window.toggleUserList = function () {
    var bar = $('onlineUsersBar');
    bar.style.display = (bar.style.display === 'none') ? 'flex' : 'none';
  };

  window.ChatClient = {openWith: openWith};

  // ── init ──────────────────────────────────────────────────────
  document.addEventListener('DOMContentLoaded', function () {
    var n = $('name');
    myName = n ? n.value : '';

    $('onlineUsersBar').addEventListener('click', function (e) {
      var chip = e.target.closest('.user-chip');
      if (chip && chip.dataset.userId) openWith(chip.dataset.userId, chip.dataset.name);
    });

    $('chatMessage').addEventListener('input', function () {
      if (!currentRoom || !connected) return;
      var now = Date.now();
      if (now - typingSentAt > 2000) {
        typingSentAt = now;
        publish('/app/chat.typing', {roomId: currentRoom});
      }
      clearTimeout(stopTypingTimer);
      stopTypingTimer = setTimeout(sendStopTyping, 3000);
    });

    connect();
  });
})();
