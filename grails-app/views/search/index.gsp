<!doctype html>
<html>
<head>
  <meta name="layout" content="search"/>
  <glass:glassCardStyles/>
  <glass:styles/>
  <glass:sliderAssets/>
  <%-- Snackbar CSS + window.SnackbarSystem / showSuccess / showWarning / showError / showInfo --%>
  <glass:snackbarStyles/>
</head>

<body>
<%-- Shows any flash.success / error / warning / info / message set by the controller as snackbars --%>
<glass:flashMessages/>

<glass:modernGlassCard
  title="Search Profiles"
  iconClass="fa-solid fa-chevron-left"
  iconController="DBoard"
  iconAction="index"
  titleHtml="true"
  subtitle="Search for matching profiles">

  <form id="searchProfileForm">
    <section>
      <glass:tabs id="searchProfileTabs" variant="pills" useShadow="false">
        <glass:tab title="Spouse Details" icon="fas fa-heart-pulse" active="true">
          <g:render template="spouseDetails" model="[spouseDetails: spouseDetails, religions: religions]"/>
        </glass:tab>
        <glass:tab title="Spouse Family Preferences" icon="fas fa-home">
          <g:render template="spouseFamilyPreferences"
                    model="[spouseFamilyPreferences: spouseFamilyPreferences, heights: heights, weights: weights]"/>
        </glass:tab>
        <glass:tab title="Additional Spouse Details" icon="fas fa-user-plus">
          <g:render template="additionalSpouseDetails"
                    model="[additionalSpouseDetails: additionalSpouseDetails, educations: educations, countries: countries]"/>
        </glass:tab>
      </glass:tabs>
    </section>

    <div class="d-flex justify-content-end">
      <glass:cardBtn label="Search" variant="cosmic" faIcon="fas fa-search" type="submit"/>
    </div>
  </form>
</glass:modernGlassCard>
<script type="text/javascript">
  // ── Small helpers ────────────────────────────────────────────────
  function getCheckedValue(name) {
    const checked = document.querySelector('input[name="' + name + '"]:checked');
    return checked ? checked.value : '';
  }

  function fieldValue(name) {
    const el = document.querySelector('[name="' + name + '"]');
    return el ? String(el.value).trim() : '';
  }

  function byId(id, fallback) {
    const el = document.getElementById(id);
    return el && el.value !== '' ? String(el.value).trim() : (fallback || '');
  }

  function setById(id, value) {
    const el = document.getElementById(id);
    if (el) el.value = value;
  }

  function toNumber(v) {
    if (v === '' || v === null || v === undefined) return null;
    const n = Number(String(v).replace(/,/g, ''));
    return isNaN(n) ? null : n;
  }

  // Reads a dual range slider. Tries the usual naming conventions for the two
  // hidden inputs, so it works whichever one the slider taglib renders.
  function readRange(name) {
    const cap = name.charAt(0).toUpperCase() + name.slice(1);
    const pairs = [
      [name + 'Min', name + 'Max'], [name + '_min', name + '_max'], [name + '-min', name + '-max'],
      ['min' + cap, 'max' + cap], [name + '[min]', name + '[max]']
    ];
    for (let i = 0; i < pairs.length; i++) {
      const lo = document.querySelector('[name="' + pairs[i][0] + '"]');
      const hi = document.querySelector('[name="' + pairs[i][1] + '"]');
      if (lo && hi) return {min: toNumber(lo.value), max: toNumber(hi.value)};
    }
    const same = document.querySelectorAll('[name="' + name + '"]');
    if (same.length >= 2) return {min: toNumber(same[0].value), max: toNumber(same[1].value)};
    if (same.length === 1 && String(same[0].value).indexOf(',') > -1) {
      const parts = same[0].value.split(',');
      return {min: toNumber(parts[0]), max: toNumber(parts[1])};
    }
    return {min: null, max: null};
  }

  document.addEventListener("DOMContentLoaded", function () {
    // Slot-scoped endpoints: the interceptor needs ?slot= on every request
    const urls = {
      spouse: "${raw(createLink(controller: 'search', action: 'saveSpouseDetails', params: [slot: request.getAttribute('currentSlot')]))}",
      spouseFamily: "${raw(createLink(controller: 'search', action: 'saveSpouseFamilyDetails', params: [slot: request.getAttribute('currentSlot')]))}",
      additional: "${raw(createLink(controller: 'search', action: 'saveAdditionalSpouseDetails', params: [slot: request.getAttribute('currentSlot')]))}",
      search: "${raw(createLink(controller: 'search', action: 'search', params: [slot: request.getAttribute('currentSlot')]))}"
    };

    // ── Snackbar notifications (glass:snackbarStyles taglib) ─────
    // Success messages stay a little shorter than warnings / errors.
    const SNACKBAR_DURATION = {success: 3500, info: 5000, warning: 6000, error: 6000};

    function notify(kind, message) {
      const type = SNACKBAR_DURATION.hasOwnProperty(kind) ? kind : 'info';
      window.SnackbarSystem.show(message, type, SNACKBAR_DURATION[type]);
    }

    // ── fetch + JSON payload ─────────────────────────────────────
    async function postJson(url, payload) {
      console.log("${params.slot}", url, payload);
      let response;
      try {
        response = await fetch(url, {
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
        console.error("Request failed (network):", netErr);
        notify('error', "Network error \u2014 please check your connection.");
        return null;
      }

      let data;
      try {
        data = await response.json();
        console.log("${params.slot}", data);

      } catch (parseErr) {
        console.error("Request failed (invalid JSON):", response.status, response.url, parseErr);
        notify('error', response.redirected
          ? "Your session has expired. Please sign in again."
          : "Unexpected server response (HTTP " + response.status + "). Check the server log.");
        return null;
      }
      return {response: response, data: data};
    }

    // Warnings can be plain strings or objects carrying a message
    function warningText(w) {
      return typeof w === 'string' ? w : ((w && w.message) || String(w));
    }

    // HTTP status decides the outcome; the body carries `message`, `count`, `warnings`,
    // `errors` and (on a hit) `redirectUrl`
    function handleResult(result, successMessage) {
      if (!result) return;
      const response = result.response;
      const data = result.data;
      console.log("data:", data);
      if (response.ok) {
        // No matches is not a failure, but it isn't a success either: show it as info
        notify(data.count === 0 ? 'info' : 'success', data.message || successMessage);
        if (data.redirectUrl) {
          // The results page shows the warnings itself (kept in the session), so just go there
          setTimeout(function () {
            window.location.href = data.redirectUrl;
          }, 1500);
        } else if (Array.isArray(data.warnings)) {
          data.warnings.forEach(function (w) {
            notify('warning', warningText(w));
          });
        }
      } else if (response.status === 400) {
        const detail = data.errors ? " " + data.errors : "";
        notify('warning', (data.message || "Please check your input and try again.") + detail);
      } else if (response.status === 401) {
        notify('error', data.message || "Your session has expired. Please sign in again.");
      } else {
        notify('error', data.message || "Something went wrong. Please try again.");
      }
    }

    async function submitSection(btn, url, payload, successMessage) {
      console.log(">>>>", btn, url, payload, successMessage);
      if (btn && btn.dataset.busy === '1') return;
      if (btn) {
        btn.dataset.busy = '1';
        btn.disabled = true;
      }
      try {
        handleResult(await postJson(url, payload), successMessage);
      } finally {
        if (btn) {
          btn.dataset.busy = '';
          btn.disabled = false;
        }
      }
    }

    // ── Payload collectors (one per tab) ─────────────────────────
    function collectSpouseDetails() {
      const age = readRange('age');
      return {
        minAge: age.min,
        maxAge: age.max,
        religion: byId('religion', "Doesn't Matter"),
        caste: byId('caste', "Doesn't Matter"),
        smokingHabit: getCheckedValue('smokingHabit'),
        drinkingHabit: getCheckedValue('drinkingHabit')
      };
    }

    function collectSpouseFamilyDetails() {
      const height = readRange('partnerHeight');
      const weight = readRange('weight');
      return {
        maritalStatus: getCheckedValue('maritalStatus'),
        children: getCheckedValue('children'),
        childrenStatus: getCheckedValue('childrenStatus'),
        minHeight: height.min,
        maxHeight: height.max,
        minWeight: weight.min,
        maxWeight: weight.max,
        familyStatus: getCheckedValue('familyStatus'),
        familyType: getCheckedValue('familyType'),
        familyValues: getCheckedValue('familyValues'),
        disabilities: getCheckedValue('disabilities')
      };
    }

    function collectAdditionalSpouseDetails() {
      return {
        education: byId('education', "Doesn't Matter"),
        profession: byId('profession'),
        salary: toNumber(byId('salary')),
        salaryFor: getCheckedValue('salaryFor'),
        workLocation: byId('workLocation'),
        workingCountry: fieldValue('country') || "Doesn't Matter",
        flag: fieldValue('flag')
      };
    }

    // ── Religion / caste ─────────────────────────────────────────
    const religionSelect = document.getElementById("religion");
    const casteSelect = document.getElementById("caste");

    const religionsData = [
      <g:each in="${religions}" var="religion" status="i">
      {
        name: "${raw(religion.name)}",
        caste: [
          <g:each in="${religion.caste}" var="caste" status="j">
          "${raw(caste)}"${j < religion.caste.size() - 1 ? ',' : ''}
          </g:each>
        ]
      }${i < religions.size() - 1 ? ',' : ''}
      </g:each>
    ];

    // Populate caste dropdown
    function populateCaste(selectedReligionName) {
      if (!casteSelect) return;
      casteSelect.innerHTML = "<option value=\"Doesn't Matter\">Doesn't Matter</option>";

      const selectedReligion = religionsData.find(religion => religion.name === selectedReligionName);
      if (selectedReligion && selectedReligion.caste) {
        selectedReligion.caste.forEach(caste => {
          const option = document.createElement('option');
          option.value = caste;
          option.textContent = caste;
          casteSelect.appendChild(option);
        });

        const savedCaste = "${spouseDetails?.caste}";
        if (savedCaste && selectedReligion.name === "${spouseDetails?.religion}") {
          casteSelect.value = savedCaste;
        }
      }
    }

    // Initialize caste on page load
    if (religionSelect && religionSelect.value) {
      populateCaste(religionSelect.value);
      casteSelect.value = "${spouseDetails?.caste}" ? "${spouseDetails?.caste?.encodeAsJavaScript()}" : "Doesn't Matter";
    }

    // Religion change handler
    if (religionSelect) {
      religionSelect.addEventListener('change', (e) => populateCaste(e.target.value));
    }

    // Use Saved Spouse Details Toggle
    const useSavedSpouseDetails = document.getElementById("useSavedSpouseDetails");
    const savedState = {
      religion: "${spouseDetails?.religion}",
      caste: "${spouseDetails?.caste}",
      smokingHabit: "${spouseDetails?.smokingHabit}",
      drinkingHabit: "${spouseDetails?.drinkingHabit}"
    };

    if (useSavedSpouseDetails) {
      useSavedSpouseDetails.addEventListener('change', function (ev) {
        if (ev.target.checked) {
          religionSelect.value = savedState.religion;
          populateCaste(savedState.religion);
          casteSelect.value = savedState.caste;

          // string concatenation on purpose: a JS template literal would be evaluated by GSP
          const smokingRadio = document.querySelector('input[name="smokingHabit"][value="' + savedState.smokingHabit + '"]');
          if (smokingRadio) smokingRadio.checked = true;

          const drinkingRadio = document.querySelector('input[name="drinkingHabit"][value="' + savedState.drinkingHabit + '"]');
          if (drinkingRadio) drinkingRadio.checked = true;
        } else {
          religionSelect.value = "Doesn't Matter";
          populateCaste("Doesn't Matter");
          casteSelect.value = "Doesn't Matter";
          document.querySelectorAll('input[name="smokingHabit"]').forEach(r => r.checked = false);
          document.querySelectorAll('input[name="drinkingHabit"]').forEach(r => r.checked = false);
        }
      });
    }

    // Save Spouse Details
    const saveSpouseDetailsBtn = document.getElementById('saveSpouseDetails');
    if (saveSpouseDetailsBtn) {
      saveSpouseDetailsBtn.addEventListener('click', function (e) {
        e.preventDefault();
        submitSection(saveSpouseDetailsBtn, urls.spouse, collectSpouseDetails(), "Spouse details saved successfully!");
      });
    }

    // Clear Spouse Details
    const clearSpouseDetailsBtn = document.getElementById('clearSpouseDetails');
    if (clearSpouseDetailsBtn) {
      clearSpouseDetailsBtn.addEventListener('click', function () {
        setById('StartingAge', '');
        setById('EndingAge', '');
        document.querySelectorAll('input[name="gender"]').forEach(r => r.checked = false);
        if (religionSelect) religionSelect.value = "Doesn't Matter";
        if (casteSelect) casteSelect.value = "Doesn't Matter";
        document.querySelectorAll('input[name="smokingHabit"]').forEach(r => r.checked = false);
        document.querySelectorAll('input[name="drinkingHabit"]').forEach(r => r.checked = false);
        if (useSavedSpouseDetails) useSavedSpouseDetails.checked = false;
        notify('info', "Spouse details cleared.");
      });
    }

    // Marital Status and Children Logic
    const maritalStatusInputs = document.querySelectorAll('input[name="maritalStatus"]');
    const childrenDiv = document.getElementById('children');
    const childStatusDiv = document.getElementById('child_status');
    const childrenInputs = document.querySelectorAll('input[name="children"]');

    maritalStatusInputs.forEach(input => {
      input.addEventListener('change', function () {
        if (this.value === 'UnMarried') {
          childrenDiv?.classList.add('d-none');
          childStatusDiv?.classList.add('d-none');
        } else {
          childrenDiv?.classList.remove('d-none');
          childrenDiv?.classList.add('animate__animated', 'animate__fadeInDown');
        }
      });
    });

    childrenInputs.forEach(input => {
      input.addEventListener('change', function () {
        if (this.value === 'No Children') {
          childStatusDiv?.classList.add('d-none');
        } else {
          childStatusDiv?.classList.remove('d-none');
          childStatusDiv?.classList.add('animate__animated', 'animate__fadeInDown');
        }
      });
    });

    // Save Spouse Family Details
    const saveSpouseFamilyDetailsBtn = document.getElementById('saveSpouseFamilyDetails');
    if (saveSpouseFamilyDetailsBtn) {
      saveSpouseFamilyDetailsBtn.addEventListener('click', function (e) {
        e.preventDefault();
        submitSection(saveSpouseFamilyDetailsBtn, urls.spouseFamily, collectSpouseFamilyDetails(), "Spouse family preferences saved successfully!");
      });
    }

    // Clear Spouse Family Details
    const clearSpouseFamilyDetailsBtn = document.getElementById('clearSpouseFamilyDetails');
    if (clearSpouseFamilyDetailsBtn) {
      clearSpouseFamilyDetailsBtn.addEventListener('click', function () {
        document.querySelectorAll('input[name="maritalStatus"]').forEach(r => r.checked = false);
        document.querySelectorAll('input[name="children"]').forEach(r => r.checked = false);
        document.querySelectorAll('input[name="childrenStatus"]').forEach(r => r.checked = false);
        document.querySelectorAll('input[name="familyStatus"]').forEach(r => r.checked = false);
        document.querySelectorAll('input[name="familyType"]').forEach(r => r.checked = false);
        document.querySelectorAll('input[name="familyValues"]').forEach(r => r.checked = false);
        document.querySelectorAll('input[name="disabilities"]').forEach(r => r.checked = false);
        const useSavedFamily = document.getElementById('useSavedSpouseFamilyDetails');
        if (useSavedFamily) useSavedFamily.checked = false;
        childrenDiv?.classList.add('d-none');
        childStatusDiv?.classList.add('d-none');
        notify('info', "Spouse family preferences cleared.");
      });
    }

    // Save Additional Spouse Details
    const saveAdditionalSpouseDetailsBtn = document.getElementById('saveAdditionalSpouseDetails');
    if (saveAdditionalSpouseDetailsBtn) {
      saveAdditionalSpouseDetailsBtn.addEventListener('click', function (e) {
        e.preventDefault();
        submitSection(saveAdditionalSpouseDetailsBtn, urls.additional, collectAdditionalSpouseDetails(), "Additional spouse details saved successfully!");
      });
    }

    // Clear Additional Spouse Details
    const clearAdditionalSpouseDetailsBtn = document.getElementById('clearAdditionalSpouseDetails');
    if (clearAdditionalSpouseDetailsBtn) {
      clearAdditionalSpouseDetailsBtn.addEventListener('click', function () {
        setById('education', "Doesn't Matter");
        setById('profession', '');
        setById('salary', '');
        setById('workLocation', '');
        document.querySelectorAll('input[name="salaryFor"]').forEach(r => r.checked = false);
        const useSavedAdditional = document.getElementById('useSavedAdditionalSpouseDetails');
        if (useSavedAdditional) useSavedAdditional.checked = false;
        notify('info', "Additional spouse details cleared.");
      });
    }

    // Search: one JSON payload carrying all three sections
    const searchForm = document.getElementById('searchProfileForm');

    if (searchForm) {
      searchForm.addEventListener('submit', function (e) {
        console.log("++++++", e.submitter);
        e.preventDefault();
        const payload = {
          spouseDetails: collectSpouseDetails(),
          spouseFamilyPreferences: collectSpouseFamilyDetails(),
          additionalSpouseDetails: collectAdditionalSpouseDetails()
        };
        submitSection(e.submitter || null, urls.search, payload, "Search complete.");
      });
    }
  });
</script>

</body>
</html>
