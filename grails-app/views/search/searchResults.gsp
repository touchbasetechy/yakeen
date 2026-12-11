<!doctype html>
<html>
<head>
  <meta name="layout" content="search"/>
  <glass:tableStyles/>
</head>

<body>
<glass:tabs id="searchResultTabs" variant="pills" accent="#a78bfa">
  <glass:tab title="List" icon="fa-solid fa-list" active="true">
    <glass:listTable
      cols="First Name, Last Name, E-Mail,Age, Gender, Religion, Caste, Smoking Habit, Drinking Habit"
      fields="first_name,last_name,e_mail,age,gender,religion,caste,smoking_habit,drinking_habit"
      data="${searchResult}"
      id="searchResultsTable"
      searchable="true"
      backAction="index"
      backController="Search"
      backIcon="fas fa-chevron-left"
      homeAction="index"
      homeController="DBoard"
      homeIcon="fas fa-home"
      caption="Search Result - ${searchResult.size()} match${searchResult.size() == 1 ? '' : 'es'}"
      emptyText="No matches found"
      rowController="spouseprofile"
      rowAction="readSpouseProfile"
      rowIdAttr="data-person-id"
      isRowClickAjax="false"
      rowTickCol="-1">
    </glass:listTable>
  </glass:tab>
  <glass:tab title="Grid" icon="fa-solid fa-table-cells-large">
    <div class="flex-container">
      <g:if test="${searchResult}">
        <g:each var="person" in="${searchResult}">
          <glass2:userCard id="${person?.id}" firstName="${person?.first_name}" lastName="${person?.last_name}"
                           email="${person?.e_mail}" gender="${person?.gender}">
            <glass2:userCardButton faIcon="eye" tooltip="View Profile" controller="spouseprofile"
                                   action="readSpouseProfile"/>
            <glass2:userCardButton faIcon="message" tooltip="Send message" controller="chat" action="open"/>
          <%-- Always add (odd clicks) / remove (even clicks). active="true" renders the button
               green on page load and starts its click counter at 1, so the first click is "remove". --%>
            <glass2:userCardButton faIcon="heart" tooltip="Shortlist" controller="shortlist"
                                   action="add" altAction="remove" ajax="true"
                                   active="${person.shortlisted ? true : false}"/>
          <%-- Show interest (odd clicks): opens the message modal, then POSTs interest/sendAjax
               with receiverId + message ONLY when the modal's button is pressed.
               Revoke interest (even clicks): POSTs interest/withdrawAjax?receiverId=.. at once.
               person.interested (set by SearchController.markInterested) renders the button in the
               pink "done" state on load, with the "Revoke interest" tooltip; its first click revokes.
               Tooltip, colour and click order follow every successful click and the server's
               "active" answer. --%>
            <glass2:userCardButton faIcon="hand" tooltip="Show interest" altTooltip="Revoke interest"
                                   controller="interest" action="sendAjax" altAction="withdrawAjax"
                                   paramName="receiverId" ajax="true" doneColor="#ff2e7e"
                                   messageModal="true" modalTitle="Show interest"
                                   modalLabel="Add a message (optional)"
                                   modalPlaceholder="Say hello and tell them why you are interested..."
                                   modalSubmit="Show interest" modalParam="message" modalMaxLength="500"
                                   active="${person.interested ? true : false}"/>
            <glass2:userCardButton faIcon="heart" tooltip="Block Profile" controller="interest" action="add"/>
          </glass2:userCard>
        </g:each>
      </g:if>
    </div>
  </glass:tab>
</glass:tabs>
<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.1.0/dist/js/bootstrap.bundle.min.js"></script>
<script type="text/javascript">
  document.addEventListener("DOMContentLoaded", function () {
    var tabNav = document.getElementById('searchResultTabs');
    if (!tabNav) return;

    var STORAGE_KEY = 'selectedTab_searchResultTabs';

    tabNav.querySelectorAll('button[data-bs-toggle="tab"]').forEach(function (btn) {
      btn.addEventListener('shown.bs.tab', function (e) {
        var target = e.target.getAttribute('data-bs-target');
        if (target) localStorage.setItem(STORAGE_KEY, target);
      });
    });

    var selectedTab = localStorage.getItem(STORAGE_KEY);
    var toActivate = selectedTab
      ? tabNav.querySelector('button[data-bs-target="' + selectedTab + '"]')
      : null;

    if (!toActivate) {
      toActivate = tabNav.querySelector('button[data-bs-toggle="tab"]');
    }

    if (toActivate) {
      var tab = bootstrap.Tab.getOrCreateInstance(toActivate);
      tab.show();
    }
  });
</script>

</body>
</html>
