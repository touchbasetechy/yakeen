<!doctype html>
<html>
<head>
  <meta name="layout" content="dboardAdd"/>
</head>

<body>
<%
  // Slot-aware URL: /ctx/u/$slot/$controller/$action?queryparams
  def slotValue = request.getAttribute('currentSlot')?.toString()?.trim()
  def ctxPath = request.contextPath ?: ''

  def withSlot = { String url ->
    if (!slotValue || !url || !url.startsWith('/') || url.startsWith('//')) return url
    String path = (ctxPath && url.startsWith(ctxPath)) ? url.substring(ctxPath.length()) : url
    String prefix = '/u/' + java.net.URLEncoder.encode(slotValue, 'UTF-8').replace('+', '%20')
    if (path == prefix || path.startsWith(prefix + '/') || path.startsWith(prefix + '?')) return url
    return ctxPath + prefix + path
  }

  // slot is NOT passed as a query param - it lives in the path
  String saveUrl = withSlot(g.createLink(controller: 'DBoard', action: 'saveTicketForAdd',
    params: [id: params?.id, ac: params?.ac]).toString())
  String indexUrl = withSlot(g.createLink(controller: 'DBoard', action: 'index').toString())
%>
<glass:modernGlassCard
  title="Add Ticket"
  iconClass="fa-solid fa-chevron-left"
  iconController="DBoard"
  iconAction="listTicketTypeForAddTicket"
  titleHtml="true"
  subtitle="Tell us about your issue">

  <form id="addTicketForm" method="post">
    <%-- ── Subject ───────────────────────────────────────────────────── --%>
    <section class="row row-padding">
      <div class="form-group col-sm-12">
        <glass:alphaNumericTextField
          name="subject" id="subject" label="Subject"
          required="true" autofocus="true"/>
      </div>
    </section>
    <%-- ── Message ──────────────────────────────────────────────────── --%>
    <section class="row row-padding">
      <div class="form-group col-sm-12">
        <glass:alphaNumericTextField
          name="message" id="message" label="Message"
          required="true"/>
      </div>
    </section>

    <div class="d-flex justify-content-end">
      <glass:cardBtn label="Save" variant="cosmic" faIcon="fas fa-save" type="submit"/>
    </div>
  </form>
</glass:modernGlassCard>
<script type="text/javascript">
  document.addEventListener("DOMContentLoaded", function () {
    const form = document.getElementById("addTicketForm");
    const saveBtn = form.querySelector('button[type="submit"]');

    const saveUrl = "${raw(saveUrl)}";
    const indexUrl = "${raw(indexUrl)}";

    // Works with whichever alert helper the layout provides
    function notify(kind, message) {
      const names = {success: 'showSuccess', warning: 'showWarning', error: 'showError'};
      if (typeof window[names[kind]] === 'function') {
        window[names[kind]](message);
      } else if (typeof window.glassAlert === 'function') {
        window.glassAlert(message, kind, kind === 'success' ? 3500 : 6000);
      } else {
        console.warn('[addTicket] no alert helper found:', kind, message);
        alert(message);
      }
    }

    form.addEventListener('submit', async function (e) {
      e.preventDefault();

      if (!form.checkValidity()) {
        form.reportValidity();
        return;
      }

      const payload = {
        subject: form.querySelector('[name="subject"]').value.trim(),
        message: form.querySelector('[name="message"]').value.trim(),
        id: "${params?.id}"
      };

      saveBtn.disabled = true;
      const originalLabel = saveBtn.innerHTML;
      saveBtn.innerHTML = '<i class="fas fa-spinner fa-spin"></i> Saving\u2026';
      console.l
      try {
        // 1. Network layer: only a rejected fetch() is a real network error
        let response;
        try {
          response = await fetch(saveUrl, {
            method: "POST",
            credentials: "same-origin",
            headers: {
              "Content-Type": "application/json",
              "Accept": "application/json",
              "X-Requested-With": "XMLHttpRequest"
            },
            body: JSON.stringify(payload)
          });
        } catch (netErr) {
          console.error("Save failed (network):", netErr);
          notify('error', "Network error \u2014 please check your connection.");
          return;
        }

        // 2. Parse layer: the server answers with JSON; anything else (login page, error page, empty body) fails here
        let data;
        try {
          data = await response.json();
        } catch (parseErr) {
          console.error("Save failed (invalid JSON):", response.status, response.url, parseErr);
          notify('error', response.redirected
            ? "Your session has expired. Please sign in again."
            : "Unexpected server response (HTTP " + response.status + "). Check the server log.");
          return;
        }

        // 3. Application layer: HTTP status decides the outcome, the body only carries `message`
        if (response.status === 200) {
          notify('success', data.message || "Ticket saved successfully!");
          setTimeout(function () {
            window.location.href = indexUrl;
          }, 1500);
        } else if (response.status === 400) {
          notify('warning', data.message || "Please check your input and try again.");
        } else if (response.status === 401) {
          notify('error', data.message || "Your session has expired. Please sign in again.");
        } else {
          notify('error', data.message || "Something went wrong. Please try again.");
        }

      } catch (err) {
        console.error("Save failed (client error):", err);
        notify('error', "Unexpected error: " + err.message);

      } finally {
        saveBtn.disabled = false;
        saveBtn.innerHTML = originalLabel;
      }
    });

    document.querySelectorAll("input[type='text']").forEach(function (input) {
      input.addEventListener("focus", function () {
        if (this.nextElementSibling) this.nextElementSibling.classList.add("active");
      });
      input.addEventListener("blur", function () {
        if (this.nextElementSibling) this.nextElementSibling.classList.remove("active");
      });
    });
  });
</script>
</body>
</html>
