<!doctype html>
<html>
<head>
  <meta name="layout" content="dboardList"/>
  <meta name="viewport" content="width=device-width, initial-scale=1.0">
  <glass:tableStyles/>
</head>

<body>
<g:set var="slot" value="${request.getAttribute('currentSlot')}"/>
<g:set var="emptyTableBody">
  <tr>
    <td>No ticket types found.</td>
    <td>
      Click
      <glass:tableActions>
        <glass:tableActionBtn
          icon="fa-solid fa-plus"
          controller="DBoard"
          action="addTicket"
          params="${[ac: 'an', slot: slot]}"
          variant="success"
          title="Add Ticket Type"/>
      </glass:tableActions>
      to raise a ticket
    </td>
    <td>
      <glass:tableBadge text="Unavailable" variant="danger" dot="true"/>
    </td>
  </tr>
</g:set>
<div class="page-wrap">
  <!-- ── Ticket type table ── -->
  <glass:listTable id="ticketTypeTable"
                   cols="Ticket Type, Description, Status"
                   caption="Available Ticket Types"
                   data="${ticketTypes}"
                   emptyTableBody="${emptyTableBody}"
                   searchable="true"
                   emptyText="No ticket types match your search"
                   backAction="listHobbiesToAdd"
                   backController="DBoard"
                   backIcon="fas fa-chevron-left"
                   homeAction="index"
                   homeController="DBoard"
                   homeIcon="fas fa-home"
                   rowController="DBoard"
                   rowAction="addTicketForAddTicket"
                   rowParams="${[ac: 'an']}"
                   isRowClickAjax="false"
                   moreController="DBoard"
                   moreAction="listMoreTicketTypes"
                   fields="name, description"
                   badgeText="Available"
                   badgeVariant="violet"
                   loadingText="Loading more ticket types…"
                   max="10"
                   rowTickCol="2">
  </glass:listTable>
</div><!-- /.page-wrap -->

<script type="text/javascript">
  (function () {
    /* ── Pre-select the row given by ?at=…&t={ticketTypeId} ──
       Ticks it and scrolls to it; if it is not in the first page, keeps
       triggering the table's infinite scroll until the row appears. */
    var params = new URLSearchParams(window.location.search);
    var target = params.get('t');
    var tbl = document.getElementById('ticketTypeTable');
    if (!params.get('at') || !target || !tbl) return;

    var tbody = tbl.querySelector('tbody');
    var found = false;

    function selectTarget() {
      if (found) return true;
      var row = tbody.querySelector('tr[data-row-id="' + String(target).replace(/"/g, '\\"') + '"]');
      if (!row) return false;
      found = true;
      if (tbl.gtDrawTick) tbl.gtDrawTick(row, -1);
      row.scrollIntoView({behavior: 'smooth', block: 'center'});
      return true;
    }

    function nudge() {
      window.scrollTo(0, document.body.scrollHeight);
    }

    if (selectTarget()) return;

    var observer = new MutationObserver(function () {
      if (selectTarget()) observer.disconnect();
      else nudge();
    });
    observer.observe(tbody, {childList: true});
    nudge();
  })();
</script>
</body>
</html>
