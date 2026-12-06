<!doctype html>
<html>
<head>
  <meta name="layout" content="search"/>
  <glass:tableStyles/>
</head>

<body>
%{--  <div class="container">--}%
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
      <g:if test="${searchResult.size() > 0}">
        <g:each var="person" in="${searchResult}">
          <glass2:userCard id="${person?.id}" firstName="${person?.first_name}" lastName="${person?.last_name}"
                           email="${person?.e_mail}" gender="${person?.gender}"/>
        </g:each>
      </g:if>
      %{--          <g:else>--}%
      %{--  --}%%{--          <div class="card flex-item border-0" style="width: 18rem;">--}%
      %{--            <img src="${resource(dir: 'images', file: 'Male-no-photo.png')}" class="card-img-top"--}%
      %{--                 alt="Profile Image">--}%

      %{--            <div class="card-body">--}%
      %{--              No matches found--}%
      %{--            </div>--}%
      %{--          </div>--}%
      %{--        </g:else>--}%
      %{--      </div>--}%

    </div>
  </glass:tab>

</glass:tabs>

%{--  </div>--}%

<script src="https://cdn.jsdelivr.net/npm/bootstrap@5.1.0/dist/js/bootstrap.bundle.min.js"></script>
<script type="text/javascript">
  document.addEventListener("DOMContentLoaded", function () {
    console.log("data>>>>>: ", "${searchResult}")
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
