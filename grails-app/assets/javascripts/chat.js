//= require_self
(function () {
  'use strict';

  var cfg = window.CHAT_CFG || {};            // { wsUrl, openUrl, uploadUrl, fileUrl, me, maxBytes, maxFiles }
  var me = String(cfg.me);
  var myName = '';
  var client = null, connected = false;
  var currentRoom = null, peer = null, roomSub = null;
  var seen = {}, lastDay = null;
  var typingSentAt = 0, stopTypingTimer = null, hideTypingTimer = null;

  // attachments
  // Limit comes from application.yml (chat.upload.maxBytes) via window.CHAT_CFG.maxBytes.
  // The fallback only applies if the page did not provide a valid value.
  var DEFAULT_MAX_BYTES = 10 * 1024 * 1024;
  var MAX_BYTES = Number(cfg.maxBytes) > 0 ? Number(cfg.maxBytes) : DEFAULT_MAX_BYTES;
  // How many files can be queued for one send (window.CHAT_CFG.maxFiles overrides)
  var MAX_FILES = Number(cfg.maxFiles) > 0 ? Number(cfg.maxFiles) : 10;
  var EXT_OK = /\.(png|jpe?g|gif|webp|pdf|docx?|xlsx?|pptx?|txt|csv|zip)$/i;
  var IMG_TYPE = /^image\/(png|jpe?g|gif|webp)$/i;        // SVG deliberately excluded (script risk)

  // Queue of files picked but not yet sent: [{file, thumbUrl, attachmentId, contentType}]
  var pendingFiles = [];
  var uploading = false;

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

  function fmtSize(b) {
    b = Number(b) || 0;
    if (b < 1024) return b + ' B';
    if (b < 1048576) return (b / 1024).toFixed(1).replace(/\.0$/, '') + ' KB';
    return (b / 1048576).toFixed(1).replace(/\.0$/, '') + ' MB';
  }

  function iconFor(name) {
    var ext = (String(name).split('.').pop() || '').toLowerCase();
    if (ext === 'pdf') return 'fa-file-pdf';
    if (ext === 'doc' || ext === 'docx') return 'fa-file-word';
    if (ext === 'xls' || ext === 'xlsx') return 'fa-file-excel';
    if (ext === 'ppt' || ext === 'pptx') return 'fa-file-powerpoint';
    if (ext === 'zip') return 'fa-file-zipper';
    if (ext === 'txt' || ext === 'csv') return 'fa-file-lines';
    if (/^(png|jpe?g|gif|webp)$/.test(ext)) return 'fa-file-image';
    return 'fa-file';
  }

  function fileUrl(id) {
    return withSlot(cfg.fileUrl + '/' + encodeURIComponent(id));
  }

  // Styles for the download buttons and the file queue. Injected from here so the feature
  // works without touching the stylesheet; move them into your CSS file if you prefer.
  function injectStyles() {
    if ($('chatAttachExtraStyles')) return;
    var s = document.createElement('style');
    s.id = 'chatAttachExtraStyles';
    s.textContent = [
      '.msg-img-wrap{position:relative;display:inline-block;max-width:100%;}',
      '.msg-dl-btn{display:inline-flex;align-items:center;justify-content:center;width:32px;height:32px;',
      '  border-radius:50%;text-decoration:none;cursor:pointer;flex:0 0 auto;border:0;}',
      '.msg-img-wrap .msg-dl-btn{position:absolute;top:8px;right:8px;background:rgba(0,0,0,.6);color:#fff;',
      '  opacity:0;transition:opacity .15s ease;}',
      '.msg-img-wrap:hover .msg-dl-btn,.msg-img-wrap:focus-within .msg-dl-btn{opacity:1;}',
      '@media (hover:none){.msg-img-wrap .msg-dl-btn{opacity:1;}}',
      '.msg-file{display:flex;align-items:center;gap:10px;}',
      '.msg-file .msg-dl-btn{background:rgba(127,127,127,.25);color:inherit;margin-left:auto;}',
      '.msg-file .msg-dl-btn:hover{background:rgba(127,127,127,.4);}',
      '.msg-file-main{display:flex;align-items:center;gap:10px;flex:1;min-width:0;color:inherit;text-decoration:none;}',
      '#chatAttachList{display:none;flex-direction:column;gap:6px;max-height:150px;overflow-y:auto;padding:6px 8px;}',
      '.attach-item{display:flex;align-items:center;gap:8px;font-size:12px;}',
      '.attach-item-thumb{width:34px;height:34px;border-radius:6px;overflow:hidden;display:flex;',
      '  align-items:center;justify-content:center;background:rgba(127,127,127,.2);flex:0 0 auto;}',
      '.attach-item-thumb img{width:100%;height:100%;object-fit:cover;}',
      '.attach-item-name{flex:1;min-width:0;overflow:hidden;text-overflow:ellipsis;white-space:nowrap;}',
      '.attach-item-size{opacity:.7;flex:0 0 auto;}',
      '.attach-item-remove{border:0;background:transparent;color:inherit;cursor:pointer;font-size:16px;',
      '  line-height:1;padding:2px 6px;flex:0 0 auto;}',
      '.attach-item-remove:disabled{opacity:.4;cursor:default;}'
    ].join('\n');
    document.head.appendChild(s);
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
    // switching to a different person drops any files picked for the previous one
    if (peer && peer.id !== userId && !uploading) clearAttachment();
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

  // Download button shown on every attachment. The "download" attribute makes the browser
  // save the file under its original name instead of navigating to it.
  function buildDownloadBtn(url, name) {
    var d = el('a', 'msg-dl-btn');
    d.href = url;
    d.setAttribute('download', name);
    d.rel = 'noopener';
    d.title = 'Download ' + name;
    d.setAttribute('aria-label', 'Download ' + name);
    d.appendChild(el('i', 'fas fa-download'));
    return d;
  }

  // Builds the image / file card for a message. The URL is always derived from the
  // numeric attachment id, never taken from the payload.
  function buildAttachment(m) {
    var url = fileUrl(m.attachmentId);
    var name = String(m.attachmentName || 'file');

    if (IMG_TYPE.test(String(m.attachmentType || ''))) {
      var wrap = el('div', 'msg-img-wrap');
      var a = el('a');
      a.href = url;
      a.rel = 'noopener';
      a.target = '_blank';
      var img = el('img', 'msg-img');
      img.src = url;
      img.alt = name;
      img.loading = 'lazy';
      img.addEventListener('load', scrollBottom);   // height is only known once loaded
      a.appendChild(img);
      wrap.appendChild(a);
      wrap.appendChild(buildDownloadBtn(url, name));
      return wrap;
    }

    var card = el('div', 'msg-file');
    var main = el('a', 'msg-file-main');
    main.href = url;
    main.rel = 'noopener';
    main.setAttribute('download', name);
    var ic = el('i', 'fas ' + iconFor(name));
    var info = el('div');
    var nm = el('div', 'msg-file-name');
    nm.textContent = name;
    var sz = el('div', 'msg-file-size');
    sz.textContent = fmtSize(m.attachmentSize);
    info.appendChild(nm);
    info.appendChild(sz);
    main.appendChild(ic);
    main.appendChild(info);
    card.appendChild(main);
    card.appendChild(buildDownloadBtn(url, name));
    return card;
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
    if (m.attachmentId) {
      bubble.classList.add('has-attach');
      bubble.appendChild(buildAttachment(m));
      if (m.content) {
        var t = el('div', 'msg-text');
        t.textContent = m.content;
        bubble.appendChild(t);
      }
    } else {
      bubble.textContent = m.content;
    }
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

  // ── attachments: selection + queue preview ────────────────────
  function setAttachStatus(text, isError) {
    var sub = $('chatAttachSub');
    if (!sub) return;
    sub.textContent = text;
    sub.classList.toggle('error', !!isError);
  }

  function setProgress(pct) {
    var wrap = $('chatAttachProgress');
    if (!wrap) return;
    wrap.classList.toggle('active', pct !== null);
    wrap.firstElementChild.style.width = (pct || 0) + '%';
  }

  function setSending(on) {
    var btn = document.querySelector('.chat-send-btn');
    if (btn) btn.disabled = !!on;
  }

  // The per-file list lives in its own container placed just above the preview box, so it
  // does not depend on how the box is laid out.
  function listEl() {
    var l = $('chatAttachList');
    if (l) return l;
    var box = $('chatAttachPreview');
    if (!box || !box.parentNode) return null;
    l = el('div');
    l.id = 'chatAttachList';
    box.parentNode.insertBefore(l, box);
    return l;
  }

  function totalSize() {
    return pendingFiles.reduce(function (sum, it) {
      return sum + (it.file.size || 0);
    }, 0);
  }

  function updateSummary() {
    var n = pendingFiles.length;
    var nameEl = $('chatAttachName');
    var thumb = $('chatAttachThumb');
    if (nameEl) nameEl.textContent = n === 1 ? (pendingFiles[0].file.name || 'file') : (n + ' files selected');
    if (thumb) {
      thumb.textContent = '';
      if (n === 1 && pendingFiles[0].thumbUrl) {
        var img = document.createElement('img');
        img.src = pendingFiles[0].thumbUrl;
        img.alt = '';
        thumb.appendChild(img);
      } else if (n === 1) {
        thumb.appendChild(el('i', 'fas ' + iconFor(pendingFiles[0].file.name)));
      } else {
        thumb.appendChild(el('i', 'fas fa-copy'));
      }
    }
    setAttachStatus(n + (n === 1 ? ' file · ' : ' files · ') + fmtSize(totalSize()), false);
  }

  function renderQueue() {
    var box = $('chatAttachPreview');
    var list = listEl();
    if (!box) return;

    if (!pendingFiles.length) {
      box.classList.remove('visible');
      if (list) {
        list.textContent = '';
        list.style.display = 'none';
      }
      var t = $('chatAttachThumb');
      if (t) t.textContent = '';
      return;
    }

    if (list) {
      list.textContent = '';
      list.style.display = 'flex';
      pendingFiles.forEach(function (item) {
        var row = el('div', 'attach-item');
        var th = el('div', 'attach-item-thumb');
        if (item.thumbUrl) {
          var im = document.createElement('img');
          im.src = item.thumbUrl;
          im.alt = '';
          th.appendChild(im);
        } else {
          th.appendChild(el('i', 'fas ' + iconFor(item.file.name)));
        }
        var nm = el('div', 'attach-item-name');
        nm.textContent = item.file.name || 'file';
        var sz = el('div', 'attach-item-size');
        sz.textContent = fmtSize(item.file.size);
        var rm = el('button', 'attach-item-remove');
        rm.type = 'button';
        rm.setAttribute('aria-label', 'Remove ' + (item.file.name || 'file'));
        rm.textContent = '\u00d7';
        rm.disabled = uploading;
        rm.addEventListener('click', function () {
          removePending(item);
        });
        row.appendChild(th);
        row.appendChild(nm);
        row.appendChild(sz);
        row.appendChild(rm);
        list.appendChild(row);
      });
    }

    box.classList.add('visible');
  }

  function removePending(item) {
    var idx = pendingFiles.indexOf(item);
    if (idx === -1) return;
    if (item.thumbUrl) URL.revokeObjectURL(item.thumbUrl);
    pendingFiles.splice(idx, 1);
    renderQueue();
    if (pendingFiles.length && !uploading) updateSummary();
  }

  function clearAttachment() {
    if (uploading) return;
    pendingFiles.forEach(function (it) {
      if (it.thumbUrl) URL.revokeObjectURL(it.thumbUrl);
    });
    pendingFiles = [];
    renderQueue();
    setProgress(null);
  }

  // Adds the picked / pasted / dropped files to the queue. Invalid files are skipped with
  // a message; the valid ones are kept.
  function selectFiles(fileList) {
    var files = Array.prototype.slice.call(fileList || []);
    if (!files.length || uploading) return;
    if (!peer) {
      setEmptyText('Pick someone from the online bar to start chatting.');
      return;
    }

    var problems = [];
    var tooMany = false;

    files.forEach(function (file) {
      var name = file.name || 'file';
      if (pendingFiles.length >= MAX_FILES) {
        tooMany = true;
        return;
      }
      if (!EXT_OK.test(name)) {
        problems.push(name + ': type not supported');
      } else if (file.size === 0) {
        problems.push(name + ': file is empty');
      } else if (file.size > MAX_BYTES) {
        problems.push(name + ': too large (max ' + fmtSize(MAX_BYTES) + ')');
      } else {
        pendingFiles.push({
          file: file,
          thumbUrl: IMG_TYPE.test(file.type || '') ? URL.createObjectURL(file) : null,
          attachmentId: null,
          contentType: null
        });
      }
    });
    if (tooMany) problems.push('only ' + MAX_FILES + ' files can be sent at once');

    renderQueue();

    var box = $('chatAttachPreview');
    if (pendingFiles.length) {
      updateSummary();
      if (problems.length) setAttachStatus('Skipped — ' + problems.join(' · '), true);
    } else if (problems.length && box) {
      // nothing valid: still show the box so the reason is visible
      box.classList.add('visible');
      var nameEl = $('chatAttachName');
      if (nameEl) nameEl.textContent = 'Nothing to send';
      var thumb = $('chatAttachThumb');
      if (thumb) thumb.textContent = '';
      setAttachStatus(problems.join(' · '), true);
    }
    $('chatMessage').focus();
  }

  // ── attachments: upload ───────────────────────────────────────
  // A response with a 2xx status but no JSON body (for example the login page that a
  // redirect ends up on) is detected and reported as what it is, and the request is marked
  // as Ajax so Spring Security answers 401 instead of redirecting to the login page.
  function uploadFile(file, room, onProgress, cb) {
    var fd = new FormData();
    fd.append('file', file);
    fd.append('roomId', room);

    var xhr = new XMLHttpRequest();
    xhr.open('POST', withSlot(cfg.uploadUrl));
    xhr.setRequestHeader('Accept', 'application/json');
    xhr.setRequestHeader('X-Requested-With', 'XMLHttpRequest');
    xhr.upload.onprogress = function (e) {
      if (e.lengthComputable) onProgress(e.loaded / e.total * 100);
    };
    xhr.onload = function () {
      var data = null;
      try {
        data = JSON.parse(xhr.responseText);
      } catch (ignore) {
      }
      var ok2xx = xhr.status >= 200 && xhr.status < 300;
      var redirectedToLogin = /\/(auth|login)(\/|$|\?)/.test(xhr.responseURL || '');

      if (ok2xx && data && data.attachmentId) cb(null, data);
      else if (xhr.status === 413) cb(new Error('File is too large (max ' + fmtSize(MAX_BYTES) + ')'));
      else if (xhr.status === 401 || redirectedToLogin) cb(new Error('Session expired, please sign in again'));
      else if (ok2xx && !data) cb(new Error('Unexpected server response (upload endpoint not reachable)'));
      else cb(new Error((data && data.error) || ('HTTP ' + xhr.status)));
    };
    xhr.onerror = function () {
      cb(new Error('network error'));
    };
    xhr.send(fd);
  }

  // Uploads the queued files one after another and sends one chat message per file, so each
  // file arrives (and is counted) as its own message. The caption goes with the first file.
  // If one file fails, the ones already sent are removed from the queue and the rest stay,
  // so pressing send again continues where it stopped. Files that were uploaded but not yet
  // announced keep their attachment id and are not uploaded twice.
  function sendQueue(room, caption) {
    var items = pendingFiles.slice();
    var total = items.length;
    var sent = 0;
    var captionPending = caption;

    function fail(msg) {
      uploading = false;
      setSending(false);
      setProgress(null);
      renderQueue();
      setAttachStatus(sent + ' of ' + total + ' sent. Failed: ' + msg + ' — press send to retry.', true);
    }

    function announce(item) {
      if (!connected) {
        fail('connection lost');
        return;
      }
      publish('/app/chat.send', {
        roomId: room,
        content: captionPending,
        messageType: IMG_TYPE.test(item.contentType || '') ? 'IMAGE' : 'FILE',
        attachmentId: item.attachmentId
      });
      if (captionPending) {
        captionPending = '';
        window.clearChatInput();
      }
      items.shift();
      removePending(item);
      sent++;
      step();
    }

    function step() {
      if (!items.length) {
        uploading = false;
        setSending(false);
        sendStopTyping();
        clearAttachment();
        return;
      }
      var item = items[0];
      setAttachStatus('Sending ' + (sent + 1) + ' of ' + total + '…', false);

      if (item.attachmentId) {
        announce(item);
        return;
      }

      uploadFile(item.file, room, function (pct) {
        setProgress(Math.round((sent + pct / 100) / total * 100));
      }, function (err, data) {
        if (err) {
          fail(err.message);
          return;
        }
        item.attachmentId = data.attachmentId;
        item.contentType = data.contentType || item.file.type || '';
        announce(item);
      });
    }

    step();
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
    if (!text && !pendingFiles.length) return;
    if (uploading) return;
    if (!peer) {
      // nobody selected yet (several users online and none picked)
      setEmptyText('Pick someone from the online bar to start chatting.');
      return;
    }
    if (!currentRoom || !connected) {
      // a user is selected (e.g. auto-selected) but the room/socket isn't ready yet;
      // keep the typed text / picked files so nothing is lost
      setEmptyText('Connecting… please send again in a moment.');
      var es = $('chatEmptyState');
      if (es && !$('messageList').querySelector('.msg-row')) es.style.display = '';
      return;
    }

    if (pendingFiles.length) {
      uploading = true;
      setSending(true);
      setProgress(0);
      renderQueue();                 // disables the per-file remove buttons while sending
      sendQueue(currentRoom, text);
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
    injectStyles();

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

    // attachment: paperclip, file input, remove-all button
    var fileInput = $('chatFileInput');
    fileInput.multiple = true;                    // allow picking several files at once
    $('chatAttachBtn').addEventListener('click', function () {
      if (!peer) {
        setEmptyText('Pick someone from the online bar to start chatting.');
        return;
      }
      fileInput.click();
    });
    fileInput.addEventListener('change', function () {
      if (fileInput.files && fileInput.files.length) selectFiles(fileInput.files);
      fileInput.value = '';                       // allow picking the same files again
    });
    $('chatAttachRemove').addEventListener('click', clearAttachment);

    // attachment: paste images/files into the textarea
    $('chatMessage').addEventListener('paste', function (e) {
      var items = (e.clipboardData && e.clipboardData.items) || [];
      var pasted = [];
      for (var i = 0; i < items.length; i++) {
        if (items[i].kind === 'file') {
          var f = items[i].getAsFile();
          if (f) pasted.push(f);
        }
      }
      if (pasted.length) {
        e.preventDefault();
        selectFiles(pasted);
      }
    });

    // attachment: drag & drop onto the chat panel
    var panel = $('glassChatPanel');
    ['dragenter', 'dragover'].forEach(function (t) {
      panel.addEventListener(t, function (e) {
        if (!e.dataTransfer || Array.prototype.indexOf.call(e.dataTransfer.types || [], 'Files') === -1) return;
        e.preventDefault();
        panel.classList.add('drag-over');
      });
    });
    panel.addEventListener('dragleave', function (e) {
      if (!panel.contains(e.relatedTarget)) panel.classList.remove('drag-over');
    });
    panel.addEventListener('drop', function (e) {
      panel.classList.remove('drag-over');
      if (!e.dataTransfer || !e.dataTransfer.files || !e.dataTransfer.files.length) return;
      e.preventDefault();
      selectFiles(e.dataTransfer.files);
    });

    connect();
  });
})();
