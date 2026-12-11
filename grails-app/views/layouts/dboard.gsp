<!doctype html>
<html lang="en" class="no-js">
<head>
  <meta http-equiv="Content-Type" content="text/html; charset=UTF-8"/>
  <meta http-equiv="X-UA-Compatible" content="IE=edge"/>
  <script src="https://kit.fontawesome.com/bb4625bf55.js" crossorigin="anonymous"></script>
  <glass:badgeStyles/>

  <title>
  <g:layoutTitle default="${grailsApplication.metadata.getApplicationName()}"/>
  </title>
  <meta name="viewport" content="width=device-width, initial-scale=1"/>
  <asset:link rel="icon" href="favicon.ico" type="image/x-ico"/>

  <%-- Bootstrap CSS --%>
  %{--  <asset:stylesheet href="bootstrap.min.css"/>--}%

  <%-- Your custom CSS (loads after Bootstrap so you can override) --%>
  <asset:stylesheet href="application.css"/>

  <%-- JavaScript bundle includes jQuery, Popper, Bootstrap in correct order --%>
  <asset:javascript src="application.js"/>
  <style>
  *, *::before, *::after {
    box-sizing: border-box;
  }

  body {
    font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, sans-serif;
    background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
    min-height: 100vh;
    padding: 40px 20px;
    display: flex;
    flex-direction: column;
    align-items: center;
    gap: 30px;
  }
  </style>
  <g:layoutHead/>

</head>
<noscript><h2 style="color: #FF0000">Your browser either can't or won't execute JavaScript!</h2></noscript>

<body>
<glass:navbar
  brand="${grailsApplication.config.getProperty('info.app.shortName')}"
  brandUrl="/"
  brandImage="${asset.assetPath(src: 'matrimony-logo.png')}">
  <li>
    <glass:popOver
      id="autoPopover"
      title="✨ Hi! ${person?.firstName}${person?.lastName}"
      content="${popperMsg}"
      placement="bottom"
      variant="aurora"
      animation="slide"
      glowEffect="true"
      autoHideDelay="7000"
      localStorageName="isPopOverShown"
      localStorageValue="true"
      showWhenValue="false">
      <i class="fas fa-info-circle"></i>
    </glass:popOver>
  </li>

  <li>
    <glass:badgeLink text="${person?.firstName + " " + person?.lastName}" variant="warning"
                     controller="profile"
                     action="index" faIcon="fas fa-user"
                     size="md"/>
  </li>
  <li>
    <g:form controller="login" action="logoutSlot" method="POST">
      <g:hiddenField name="slot" value="${params.slot}"/>
      <glass:cardBtn label="Sign Out" variant="cosmic" faIcon="fa-solid fa-right-from-bracket" type="submit"/>
    </g:form>
  </li>
  <li>
    %{--    <ul class="navbar-nav ms-auto align-items-center gap-2">--}%

    <%-- The dropdown renders as an <li>, so it goes straight into the navbar <ul>.
         count is optional: when omitted it is the number of unread="true" items. --%>
    <ntf:dropdown id="notifMenu" title="Notifications"
                  allController="notification" allAction="index" allLabel="View all notifications">

    <%-- 1. normal link: /u/{currentSlot}/interest/received  (or /interest/received without a slot) --%>
      <ntf:item controller="interest" action="received"
                label="New interest received" description="Aisha Khan showed interest in your profile"
                time="2m" unread="true"/>

    <%-- 2. link with query params --%>
      <ntf:item controller="spouseprofile" action="readSpouseProfile" params="[id: 7]"
                label="Profile viewed" description="Omar Siddiqui viewed your profile"
                time="1h" unread="true"/>

    <%-- 3. ajax link: fetch() on click, the HTML answer is injected into #detailPane --%>
      <ntf:item controller="notification" action="detail" params="[id: 3]"
                isAjax="true" ajaxTarget="#detailPane"
                label="Shortlist update" description="Your shortlist was refreshed"
                time="3h" unread="true"/>

    <%-- 4. already read (no unread attribute), custom icon class, description from the tag body --%>
      <ntf:item controller="chat" action="open" params="[id: 9]" icon="fa-solid fa-message"
                label="Message from Zaid" time="Yesterday">Assalamu alaikum, thank you for your interest.</ntf:item>

    %{--      <%-- 5. dynamic list from the controller model (notifications) --%>--}%
    %{--        <g:each in="${notifications}" var="n">--}%
    %{--          <ntf:item controller="notification" action="show" params="[id: n.id]"--}%
    %{--                    label="${n.title}" description="${n.summary}"--}%
    %{--                    time="${n.timeAgo}" unread="${!n.read}"/>--}%
    %{--        </g:each>--}%
    </ntf:dropdown>
    %{--    </ul>--}%
  </li>
</glass:navbar>

<header>
  <div class="page_header">
  </div>
</header>

<g:layoutBody/>
<glass:simplefooter companyName="${grailsApplication.metadata.getApplicationName()}"/>
<!-- SockJS -->
<script src="https://cdn.jsdelivr.net/npm/sockjs-client@1.6.1/dist/sockjs.min.js"></script>
<!-- STOMP.js -->
<script src="https://cdn.jsdelivr.net/npm/@stomp/stompjs@7.0.0/bundles/stomp.umd.min.js"></script>

</body>
</html>
