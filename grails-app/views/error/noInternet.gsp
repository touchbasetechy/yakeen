<!DOCTYPE html>
<html lang="en">
<head>
  <%-- No main layout on purpose: it may load CDN assets that fail while offline.
       Everything (CSS, JS, Font Awesome Free SVG icons) is embedded so this page works fully offline.
       Font Awesome Free 7.3.1 by @fontawesome - https://fontawesome.com
       License - https://fontawesome.com/license/free (Icons: CC BY 4.0) Copyright 2026 Fonticons, Inc. --%>
  <meta charset="UTF-8"/>
  <meta http-equiv="X-UA-Compatible" content="IE=edge"/>
  <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover"/>
  <meta name="theme-color" content="#0f172a"/>
  <meta name="color-scheme" content="dark"/>
  <title>No Internet Connection</title>
  <style>
  /* ---------- Base (mobile first) ---------- */
  *, *::before, *::after {
    box-sizing: border-box;
  }

  html {
    -webkit-text-size-adjust: 100%;
    text-size-adjust: 100%;
    overscroll-behavior-y: contain; /* we provide our own pull-to-retry */
  }

  body {
    margin: 0;
    min-height: 100vh;
    min-height: 100dvh;
    font-family: system-ui, -apple-system, "Segoe UI", Roboto, "Helvetica Neue", Arial, sans-serif;
    color: #f8fafc;
    background: #0f172a;
    overflow-x: hidden;
    -webkit-font-smoothing: antialiased;
    -moz-osx-font-smoothing: grayscale;
    -webkit-tap-highlight-color: transparent;
  }

  .icon {
    width: 1em;
    height: 1em;
    fill: currentColor;
    display: inline-block;
    vertical-align: -0.125em;
    flex-shrink: 0;
  }

  /* ---------- Animated background ---------- */
  .bg {
    position: fixed;
    top: 0;
    right: 0;
    bottom: 0;
    left: 0;
    z-index: 0;
    overflow: hidden;
    background: #0f172a;
    background: linear-gradient(135deg, #0f172a 0%, #1e1b4b 50%, #312e81 100%);
  }

  .blob {
    position: absolute;
    border-radius: 50%;
    -webkit-filter: blur(60px);
    filter: blur(60px);
    opacity: .55;
    will-change: transform;
    -webkit-animation: floaty 18s ease-in-out infinite;
    animation: floaty 18s ease-in-out infinite;
  }

  .blob.b1 {
    width: 60vmax;
    height: 60vmax;
    max-width: 520px;
    max-height: 520px;
    top: -12%;
    left: -18%;
    background: #6366f1;
  }

  .blob.b2 {
    width: 55vmax;
    height: 55vmax;
    max-width: 480px;
    max-height: 480px;
    bottom: -14%;
    right: -16%;
    background: #ec4899;
    -webkit-animation-delay: -6s;
    animation-delay: -6s;
  }

  .blob.b3 {
    width: 40vmax;
    height: 40vmax;
    max-width: 360px;
    max-height: 360px;
    top: 38%;
    left: 42%;
    background: #06b6d4;
    opacity: .35;
    -webkit-animation-delay: -11s;
    animation-delay: -11s;
  }

  @-webkit-keyframes floaty {
    0%, 100% {
      -webkit-transform: translate3d(0, 0, 0) scale(1);
    }
    50% {
      -webkit-transform: translate3d(40px, -30px, 0) scale(1.12);
    }
  }

  @keyframes floaty {
    0%, 100% {
      transform: translate3d(0, 0, 0) scale(1);
    }
    50% {
      transform: translate3d(40px, -30px, 0) scale(1.12);
    }
  }

  /* ---------- Layout ---------- */
  .wrap {
    position: relative;
    z-index: 1;
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    -webkit-box-pack: center;
    -ms-flex-pack: center;
    justify-content: center;
    min-height: 100vh;
    min-height: 100dvh;
    padding: 16px;
    padding: max(16px, env(safe-area-inset-top)) max(16px, env(safe-area-inset-right)) max(16px, env(safe-area-inset-bottom)) max(16px, env(safe-area-inset-left));
  }

  /* ---------- Glass ---------- */
  .glass {
    background: rgba(255, 255, 255, .10);
    border: 1px solid rgba(255, 255, 255, .22);
    -webkit-backdrop-filter: blur(24px) saturate(160%);
    backdrop-filter: blur(24px) saturate(160%);
    box-shadow: 0 8px 32px rgba(2, 6, 23, .45), inset 0 1px 0 rgba(255, 255, 255, .28);
  }

  @supports not ((-webkit-backdrop-filter: blur(1px)) or (backdrop-filter: blur(1px))) {
    .glass {
      background: rgba(30, 41, 59, .88);
    }

    /* graceful fallback (e.g. old Firefox/Android WebView) */
  }

  .card {
    width: 100%;
    max-width: 460px;
    padding: 28px 20px 22px;
    border-radius: 28px;
    text-align: center;
    -webkit-transition: -webkit-transform .25s ease;
    transition: transform .25s ease;
  }

  .card.dragging {
    -webkit-transition: none;
    transition: none;
  }

  /* ---------- Hero icon ---------- */
  .hero {
    position: relative;
    width: 112px;
    height: 112px;
    margin: 0 auto 18px;
    border-radius: 50%;
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    -webkit-box-pack: center;
    -ms-flex-pack: center;
    justify-content: center;
    font-size: 52px;
  }

  .hero::before, .hero::after {
    content: "";
    position: absolute;
    top: 0;
    right: 0;
    bottom: 0;
    left: 0;
    border-radius: 50%;
    border: 2px solid rgba(248, 113, 113, .55);
    -webkit-animation: ping 2.4s cubic-bezier(0, 0, .2, 1) infinite;
    animation: ping 2.4s cubic-bezier(0, 0, .2, 1) infinite;
  }

  .hero::after {
    -webkit-animation-delay: 1.2s;
    animation-delay: 1.2s;
  }

  @-webkit-keyframes ping {
    0% {
      -webkit-transform: scale(1);
      opacity: .9;
    }
    100% {
      -webkit-transform: scale(1.7);
      opacity: 0;
    }
  }

  @keyframes ping {
    0% {
      transform: scale(1);
      opacity: .9;
    }
    100% {
      transform: scale(1.7);
      opacity: 0;
    }
  }

  .hero .ico-wifi, .hero .ico-ok {
    position: absolute;
    -webkit-transition: opacity .3s, -webkit-transform .3s;
    transition: opacity .3s, transform .3s;
  }

  .hero .ico-wifi {
    color: #e2e8f0;
  }

  .hero .ico-ok {
    color: #34d399;
    opacity: 0;
    -webkit-transform: scale(.5);
    transform: scale(.5);
  }

  .hero .badge {
    position: absolute;
    right: -2px;
    bottom: -2px;
    width: 38px;
    height: 38px;
    border-radius: 50%;
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    -webkit-box-pack: center;
    -ms-flex-pack: center;
    justify-content: center;
    font-size: 38px;
    color: #f87171;
    background: #0f172a;
    border: 3px solid #0f172a;
    -webkit-transition: opacity .3s;
    transition: opacity .3s;
  }

  .card[data-state="checking"] .hero::before, .card[data-state="checking"] .hero::after {
    border-color: rgba(251, 191, 36, .55);
  }

  .card[data-state="checking"] .hero .badge {
    color: #fbbf24;
  }

  .card[data-state="online"] .hero::before, .card[data-state="online"] .hero::after {
    border-color: rgba(52, 211, 153, .6);
  }

  .card[data-state="online"] .hero .ico-wifi {
    opacity: 0;
    -webkit-transform: scale(.5);
    transform: scale(.5);
  }

  .card[data-state="online"] .hero .ico-ok {
    opacity: 1;
    -webkit-transform: scale(1);
    transform: scale(1);
  }

  .card[data-state="online"] .hero .badge {
    opacity: 0;
  }

  /* ---------- Status chip ---------- */
  .chip {
    display: -webkit-inline-box;
    display: -ms-inline-flexbox;
    display: inline-flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    padding: 6px 14px;
    border-radius: 999px;
    font-size: 13px;
    font-weight: 600;
    letter-spacing: .02em;
    background: rgba(248, 113, 113, .16);
    border: 1px solid rgba(248, 113, 113, .4);
    color: #fecaca;
  }

  .chip .dot {
    width: 8px;
    height: 8px;
    margin-right: 8px;
    border-radius: 50%;
    background: #f87171;
    -webkit-animation: blink 1.4s ease-in-out infinite;
    animation: blink 1.4s ease-in-out infinite;
  }

  @-webkit-keyframes blink {
    50% {
      opacity: .35;
    }
  }

  @keyframes blink {
    50% {
      opacity: .35;
    }
  }

  .card[data-state="checking"] .chip {
    background: rgba(251, 191, 36, .16);
    border-color: rgba(251, 191, 36, .4);
    color: #fde68a;
  }

  .card[data-state="checking"] .chip .dot {
    background: #fbbf24;
  }

  .card[data-state="online"] .chip {
    background: rgba(52, 211, 153, .16);
    border-color: rgba(52, 211, 153, .4);
    color: #a7f3d0;
  }

  .card[data-state="online"] .chip .dot {
    background: #34d399;
    -webkit-animation: none;
    animation: none;
  }

  /* ---------- Text ---------- */
  .title {
    margin: 16px 0 10px;
    font-size: 26px;
    line-height: 1.15;
    font-weight: 800;
    letter-spacing: -.02em;
    color: #fff;
    background: -webkit-linear-gradient(135deg, #fff 30%, #c7d2fe);
    background: linear-gradient(135deg, #fff 30%, #c7d2fe);
    -webkit-background-clip: text;
    background-clip: text;
    -webkit-text-fill-color: transparent;
  }

  .message {
    margin: 0 auto 18px;
    max-width: 380px;
    font-size: 15px;
    line-height: 1.55;
    color: rgba(226, 232, 240, .8);
  }

  .return {
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    margin: 0 auto 18px;
    padding: 10px 14px;
    max-width: 100%;
    border-radius: 14px;
    font-size: 13px;
    color: rgba(226, 232, 240, .85);
    background: rgba(255, 255, 255, .07);
    border: 1px solid rgba(255, 255, 255, .14);
  }

  .return .icon {
    margin-right: 10px;
    color: #a5b4fc;
    font-size: 15px;
  }

  .return .label {
    margin-right: 8px;
    opacity: .65;
    white-space: nowrap;
  }

  .return .path {
    min-width: 0;
    overflow: hidden;
    text-overflow: ellipsis;
    white-space: nowrap;
    font-family: ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
  }

  /* ---------- Button ---------- */
  .btn {
    position: relative;
    overflow: hidden;
    display: -webkit-inline-box;
    display: -ms-inline-flexbox;
    display: inline-flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    -webkit-box-pack: center;
    -ms-flex-pack: center;
    justify-content: center;
    width: 100%;
    max-width: 320px;
    min-height: 52px; /* comfortable touch target */
    padding: 0 28px;
    border: 1px solid rgba(255, 255, 255, .3);
    border-radius: 16px;
    font: inherit;
    font-size: 16px;
    font-weight: 700;
    color: #fff;
    background: #6366f1;
    background: linear-gradient(135deg, #6366f1, #8b5cf6);
    box-shadow: 0 8px 24px rgba(99, 102, 241, .45), inset 0 1px 0 rgba(255, 255, 255, .35);
    cursor: pointer;
    touch-action: manipulation;
    -webkit-user-select: none;
    user-select: none;
    -webkit-appearance: none;
    appearance: none;
    -webkit-transition: -webkit-transform .15s ease, box-shadow .2s ease, opacity .2s;
    transition: transform .15s ease, box-shadow .2s ease, opacity .2s;
  }

  .btn .icon {
    margin-right: 10px;
    font-size: 18px;
  }

  .btn:hover {
    box-shadow: 0 10px 30px rgba(99, 102, 241, .6), inset 0 1px 0 rgba(255, 255, 255, .4);
  }

  .btn:active {
    -webkit-transform: scale(.97);
    transform: scale(.97);
  }

  .btn:focus-visible {
    outline: 3px solid #c7d2fe;
    outline-offset: 3px;
  }

  .btn:disabled {
    opacity: .75;
    cursor: progress;
  }

  .btn.is-checking .icon {
    -webkit-animation: spin .9s linear infinite;
    animation: spin .9s linear infinite;
  }

  @-webkit-keyframes spin {
    to {
      -webkit-transform: rotate(360deg);
    }
  }

  @keyframes spin {
    to {
      transform: rotate(360deg);
    }
  }

  .ripple {
    position: absolute;
    border-radius: 50%;
    pointer-events: none;
    background: rgba(255, 255, 255, .45);
    -webkit-transform: scale(0);
    transform: scale(0);
    -webkit-animation: ripple .6s ease-out forwards;
    animation: ripple .6s ease-out forwards;
  }

  @-webkit-keyframes ripple {
    to {
      -webkit-transform: scale(4);
      opacity: 0;
    }
  }

  @keyframes ripple {
    to {
      transform: scale(4);
      opacity: 0;
    }
  }

  /* ---------- Progress + stats ---------- */
  .progress {
    height: 4px;
    margin: 18px auto 0;
    max-width: 320px;
    border-radius: 4px;
    overflow: hidden;
    background: rgba(255, 255, 255, .14);
  }

  .progress .bar {
    height: 100%;
    width: 0;
    border-radius: 4px;
    background: #818cf8;
    background: linear-gradient(90deg, #818cf8, #f0abfc);
  }

  @-webkit-keyframes fill {
    from {
      width: 0;
    }
    to {
      width: 100%;
    }
  }

  @keyframes fill {
    from {
      width: 0;
    }
    to {
      width: 100%;
    }
  }

  .status-line {
    min-height: 20px;
    margin: 12px 0 0;
    padding: 0 6px;
    overflow-wrap: anywhere;
    word-wrap: break-word;
    font-size: 13px;
    color: rgba(226, 232, 240, .7);
  }

  .card[data-state="online"] .status-line {
    color: #6ee7b7;
    font-weight: 600;
  }

  .stats {
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -ms-flex-pack: distribute;
    justify-content: space-around;
    margin-top: 16px;
    font-size: 12px;
    color: rgba(226, 232, 240, .6);
  }

  .stats .icon {
    margin-right: 6px;
    color: #a5b4fc;
  }

  /* ---------- Tips ---------- */
  .tips {
    list-style: none;
    margin: 22px 0 0;
    padding: 18px 0 0;
    border-top: 1px solid rgba(255, 255, 255, .14);
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -webkit-box-orient: vertical;
    -webkit-box-direction: normal;
    -ms-flex-direction: column;
    flex-direction: column;
    text-align: left;
  }

  .tips li {
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    padding: 10px 12px;
    margin-bottom: 8px;
    border-radius: 14px;
    font-size: 13px;
    line-height: 1.35;
    color: rgba(226, 232, 240, .85);
    background: rgba(255, 255, 255, .06);
    border: 1px solid rgba(255, 255, 255, .1);
  }

  .tips li:last-child {
    margin-bottom: 0;
  }

  .tips .icon {
    margin-right: 12px;
    font-size: 18px;
    color: #c4b5fd;
  }

  /* ---------- Touch: pull-to-retry ---------- */
  .pull {
    position: fixed;
    top: 0;
    left: 50%;
    z-index: 5;
    width: 44px;
    height: 44px;
    border-radius: 50%;
    display: -webkit-box;
    display: -ms-flexbox;
    display: flex;
    -webkit-box-align: center;
    -ms-flex-align: center;
    align-items: center;
    -webkit-box-pack: center;
    -ms-flex-pack: center;
    justify-content: center;
    font-size: 18px;
    color: #fff;
    opacity: 0;
    pointer-events: none;
    -webkit-transform: translate(-50%, -60px);
    transform: translate(-50%, -60px);
  }

  .touch-hint {
    display: none;
    margin: 14px 0 0;
    font-size: 12px;
    color: rgba(226, 232, 240, .55);
  }

  .touch-hint .icon {
    margin-right: 6px;
  }

  @media (hover: none) and (pointer: coarse) {
    .touch-hint {
      display: block;
    }
  }

  /* ---------- Larger screens ---------- */
  @media (min-width: 600px) {
    .card {
      padding: 40px 36px 30px;
      border-radius: 32px;
      max-width: 520px;
    }

    .title {
      font-size: 32px;
    }

    .message {
      font-size: 16px;
    }

    .hero {
      width: 128px;
      height: 128px;
      font-size: 60px;
    }

    .tips {
      -webkit-box-orient: horizontal;
      -ms-flex-direction: row;
      flex-direction: row;
    }

    .tips li {
      -webkit-box-orient: vertical;
      -ms-flex-direction: column;
      flex-direction: column;
      -webkit-box-flex: 1;
      -ms-flex: 1;
      flex: 1;
      margin: 0 6px;
      text-align: center;
    }

    .tips li:last-child {
      margin: 0 6px;
    }

    .tips .icon {
      margin: 0 0 8px;
      font-size: 22px;
    }
  }

  /* ---------- Accessibility ---------- */
  @media (prefers-reduced-motion: reduce) {
    *, *::before, *::after {
      -webkit-animation-duration: .001ms !important;
      animation-duration: .001ms !important;
      -webkit-animation-iteration-count: 1 !important;
      animation-iteration-count: 1 !important;
      -webkit-transition-duration: .001ms !important;
      transition-duration: .001ms !important;
    }
  }
  </style>
</head>

<body>

<svg xmlns="http://www.w3.org/2000/svg" aria-hidden="true" focusable="false"
     style="position:absolute;width:0;height:0;overflow:hidden">
  <symbol id="i-wifi" viewBox="0 0 576 512"><path
    d="M288 96c-90.9 0-173.2 36-233.7 94.6-12.7 12.3-33 12-45.2-.7s-12-33 .7-45.2C81.7 74.9 179.9 32 288 32S494.3 74.9 566.3 144.7c12.7 12.3 13 32.6 .7 45.2s-32.6 13-45.2 .7C461.2 132 378.9 96 288 96zM240 432a48 48 0 1 1 96 0 48 48 0 1 1 -96 0zM168 326.2c-11.7 13.3-31.9 14.5-45.2 2.8s-14.5-31.9-2.8-45.2C161 237.4 221.1 208 288 208s127 29.4 168 75.8c11.7 13.3 10.4 33.5-2.8 45.2s-33.5 10.4-45.2-2.8C378.6 292.9 335.8 272 288 272s-90.6 20.9-120 54.2z"/>
  </symbol>
  <symbol id="i-circle-xmark" viewBox="0 0 512 512"><path
    d="M256 512a256 256 0 1 0 0-512 256 256 0 1 0 0 512zM167 167c9.4-9.4 24.6-9.4 33.9 0l55 55 55-55c9.4-9.4 24.6-9.4 33.9 0s9.4 24.6 0 33.9l-55 55 55 55c9.4 9.4 9.4 24.6 0 33.9s-24.6 9.4-33.9 0l-55-55-55 55c-9.4 9.4-24.6 9.4-33.9 0s-9.4-24.6 0-33.9l55-55-55-55c-9.4-9.4-9.4-24.6 0-33.9z"/>
  </symbol>
  <symbol id="i-circle-check" viewBox="0 0 512 512"><path
    d="M256 512a256 256 0 1 1 0-512 256 256 0 1 1 0 512zM374 145.7c-10.7-7.8-25.7-5.4-33.5 5.3L221.1 315.2 169 263.1c-9.4-9.4-24.6-9.4-33.9 0s-9.4 24.6 0 33.9l72 72c5 5 11.8 7.5 18.8 7s13.4-4.1 17.5-9.8L379.3 179.2c7.8-10.7 5.4-25.7-5.3-33.5z"/>
  </symbol>
  <symbol id="i-arrows-rotate" viewBox="0 0 512 512"><path
    d="M65.9 228.5c13.3-93 93.4-164.5 190.1-164.5 53 0 101 21.5 135.8 56.2 .2 .2 .4 .4 .6 .6l7.6 7.2-47.9 0c-17.7 0-32 14.3-32 32s14.3 32 32 32l128 0c17.7 0 32-14.3 32-32l0-128c0-17.7-14.3-32-32-32s-32 14.3-32 32l0 53.4-11.3-10.7C390.5 28.6 326.5 0 256 0 127 0 20.3 95.4 2.6 219.5 .1 237 12.2 253.2 29.7 255.7s33.7-9.7 36.2-27.1zm443.5 64c2.5-17.5-9.7-33.7-27.1-36.2s-33.7 9.7-36.2 27.1c-13.3 93-93.4 164.5-190.1 164.5-53 0-101-21.5-135.8-56.2-.2-.2-.4-.4-.6-.6l-7.6-7.2 47.9 0c17.7 0 32-14.3 32-32s-14.3-32-32-32L32 320c-8.5 0-16.7 3.4-22.7 9.5S-.1 343.7 0 352.3l1 127c.1 17.7 14.6 31.9 32.3 31.7S65.2 496.4 65 478.7l-.4-51.5 10.7 10.1c46.3 46.1 110.2 74.7 180.7 74.7 129 0 235.7-95.4 253.4-219.5z"/>
  </symbol>
  <symbol id="i-link" viewBox="0 0 576 512"><path
    d="M419.5 96c-16.6 0-32.7 4.5-46.8 12.7-15.8-16-34.2-29.4-54.5-39.5 28.2-24 64.1-37.2 101.3-37.2 86.4 0 156.5 70 156.5 156.5 0 41.5-16.5 81.3-45.8 110.6l-71.1 71.1c-29.3 29.3-69.1 45.8-110.6 45.8-86.4 0-156.5-70-156.5-156.5 0-1.5 0-3 .1-4.5 .5-17.7 15.2-31.6 32.9-31.1s31.6 15.2 31.1 32.9c0 .9 0 1.8 0 2.6 0 51.1 41.4 92.5 92.5 92.5 24.5 0 48-9.7 65.4-27.1l71.1-71.1c17.3-17.3 27.1-40.9 27.1-65.4 0-51.1-41.4-92.5-92.5-92.5zM275.2 173.3c-1.9-.8-3.8-1.9-5.5-3.1-12.6-6.5-27-10.2-42.1-10.2-24.5 0-48 9.7-65.4 27.1L91.1 258.2c-17.3 17.3-27.1 40.9-27.1 65.4 0 51.1 41.4 92.5 92.5 92.5 16.5 0 32.6-4.4 46.7-12.6 15.8 16 34.2 29.4 54.6 39.5-28.2 23.9-64 37.2-101.3 37.2-86.4 0-156.5-70-156.5-156.5 0-41.5 16.5-81.3 45.8-110.6l71.1-71.1c29.3-29.3 69.1-45.8 110.6-45.8 86.6 0 156.5 70.6 156.5 156.9 0 1.3 0 2.6 0 3.9-.4 17.7-15.1 31.6-32.8 31.2s-31.6-15.1-31.2-32.8c0-.8 0-1.5 0-2.3 0-33.7-18-63.3-44.8-79.6z"/>
  </symbol>
  <symbol id="i-clock" viewBox="0 0 512 512"><path
    d="M256 0a256 256 0 1 1 0 512 256 256 0 1 1 0-512zM232 120l0 136c0 8 4 15.5 10.7 20l96 64c11 7.4 25.9 4.4 33.3-6.7s4.4-25.9-6.7-33.3L280 243.2 280 120c0-13.3-10.7-24-24-24s-24 10.7-24 24z"/>
  </symbol>
  <symbol id="i-plug" viewBox="0 0 448 512"><path
    d="M128-32c17.7 0 32 14.3 32 32l0 96 128 0 0-96c0-17.7 14.3-32 32-32s32 14.3 32 32l0 96 64 0c17.7 0 32 14.3 32 32s-14.3 32-32 32l0 64c0 95.1-69.2 174.1-160 189.3l0 66.7c0 17.7-14.3 32-32 32s-32-14.3-32-32l0-66.7C101.2 398.1 32 319.1 32 224l0-64c-17.7 0-32-14.3-32-32S14.3 96 32 96l64 0 0-96c0-17.7 14.3-32 32-32z"/>
  </symbol>
  <symbol id="i-power-off" viewBox="0 0 512 512"><path
    d="M288 0c0-17.7-14.3-32-32-32S224-17.7 224 0l0 256c0 17.7 14.3 32 32 32s32-14.3 32-32L288 0zM146.3 98.4c14.5-10.1 18-30.1 7.9-44.6s-30.1-18-44.6-7.9C43.4 92.1 0 169 0 256 0 397.4 114.6 512 256 512S512 397.4 512 256c0-87-43.4-163.9-109.7-210.1-14.5-10.1-34.4-6.6-44.6 7.9s-6.6 34.4 7.9 44.6c49.8 34.8 82.3 92.4 82.3 157.6 0 106-86 192-192 192S64 362 64 256c0-65.2 32.5-122.9 82.3-157.6z"/>
  </symbol>
  <symbol id="i-hand-pointer" viewBox="0 0 448 512"><path
    d="M128 40c0-22.1 17.9-40 40-40s40 17.9 40 40l0 148.2c8.5-7.6 19.7-12.2 32-12.2 20.6 0 38.2 13 45 31.2 8.8-9.3 21.2-15.2 35-15.2 25.3 0 46 19.5 47.9 44.3 8.5-7.7 19.8-12.3 32.1-12.3 26.5 0 48 21.5 48 48l0 112c0 70.7-57.3 128-128 128l-85.3 0c-5 0-9.9-.3-14.7-1-55.3-5.6-106.2-34-140-79L8 336c-13.3-17.7-9.7-42.7 8-56s42.7-9.7 56 8l56 74.7 0-322.7zM240 304c0-8.8-7.2-16-16-16s-16 7.2-16 16l0 96c0 8.8 7.2 16 16 16s16-7.2 16-16l0-96zm48-16c-8.8 0-16 7.2-16 16l0 96c0 8.8 7.2 16 16 16s16-7.2 16-16l0-96c0-8.8-7.2-16-16-16zm80 16c0-8.8-7.2-16-16-16s-16 7.2-16 16l0 96c0 8.8 7.2 16 16 16s16-7.2 16-16l0-96z"/>
  </symbol>
</svg>

<div class="bg" aria-hidden="true">
  <span class="blob b1"></span>
  <span class="blob b2"></span>
  <span class="blob b3"></span>
</div>

<div class="pull glass" id="pull" aria-hidden="true">
  <svg class="icon" id="pullIcon"><use href="#i-arrows-rotate" xlink:href="#i-arrows-rotate"></use></svg>
</div>

<main class="wrap" id="app" data-status-url="${createLink(uri: '/connectivity/status')}" data-return-url="${returnUrl}">
  <section class="card glass" id="card" data-state="checking">

    <div class="hero glass" aria-hidden="true">
      <svg class="icon ico-wifi"><use href="#i-wifi" xlink:href="#i-wifi"></use></svg>
      <svg class="icon ico-ok"><use href="#i-circle-check" xlink:href="#i-circle-check"></use></svg>
      <span class="badge"><svg class="icon"><use href="#i-circle-xmark" xlink:href="#i-circle-xmark"></use></svg></span>
    </div>

    <div class="chip" role="status" aria-live="polite">
      <span class="dot"></span><span id="chipText">Checking connection…</span>
    </div>

    <h1 class="title" id="title">No Internet Connection</h1>

    <p class="message" id="message">
      We can't reach the internet right now. Hang tight, this page reloads automatically the moment you're back online.
    </p>

    <div class="return" id="returnBox">
      <svg class="icon"><use href="#i-link" xlink:href="#i-link"></use></svg>
      <span class="label">Returning to</span>
      <span class="path" id="returnPath">/</span>
    </div>

    <button type="button" class="btn" id="retryBtn">
      <svg class="icon"><use href="#i-arrows-rotate" xlink:href="#i-arrows-rotate"></use></svg>
      <span id="btnText">Retry Now</span>
    </button>

    <div class="progress" aria-hidden="true"><div class="bar" id="bar"></div></div>

    <p class="status-line" id="statusLine"></p>

    <div class="stats">
      <span><svg class="icon"><use href="#i-arrows-rotate" xlink:href="#i-arrows-rotate"></use></svg><span
        id="attempts">0</span> checks</span>
      <span><svg class="icon"><use href="#i-clock" xlink:href="#i-clock"></use></svg>Last: <span id="lastCheck">–</span>
      </span>
    </div>

    <ul class="tips">
      <li><svg class="icon"><use href="#i-wifi" xlink:href="#i-wifi"></use></svg>Check Wi-Fi or mobile data</li>
      <li><svg class="icon"><use href="#i-plug" xlink:href="#i-plug"></use></svg>Check network cables</li>
      <li><svg class="icon"><use href="#i-power-off" xlink:href="#i-power-off"></use></svg>Restart your router</li>
    </ul>

    <p class="touch-hint"><svg class="icon"><use href="#i-hand-pointer" xlink:href="#i-hand-pointer"></use>
    </svg>Pull down anywhere to retry</p>
  </section>
</main>

<script>
  (function () {
    'use strict';

    var POLL_MS = 3000;       // time between automatic checks
    var TIMEOUT_MS = 10000;   // per-check timeout (server probes several hosts)
    var PULL_TRIGGER = 110;   // px of finger drag that triggers a retry

    // Browser-side verification: "Back online" is NEVER shown unless the browser itself can reach the internet.
    // Set REQUIRE_CLIENT_PROBE to false only if your users' networks block all of these hosts.
    var REQUIRE_CLIENT_PROBE = true;
    var CLIENT_PROBE_TIMEOUT_MS = 5000;
    var CLIENT_PROBE_URLS = [
      'https://www.gstatic.com/generate_204',
      'https://www.cloudflare.com/cdn-cgi/trace',
      'https://www.google.com/favicon.ico'
    ];

    function $(id) {
      return document.getElementById(id);
    }

    var statusUrl = $('app').getAttribute('data-status-url');
    var returnUrl = $('app').getAttribute('data-return-url') || '/';
    // only same-site relative paths (blocks open redirects: "//host", "/\host", "http://...")
    if (returnUrl.charAt(0) !== '/' || returnUrl.charAt(1) === '/' || returnUrl.charAt(1) === '\\') {
      returnUrl = '/';
    }

    var card = $('card'), btn = $('retryBtn'), btnText = $('btnText'), bar = $('bar');
    var chipText = $('chipText'), statusLine = $('statusLine');
    var pull = $('pull'), pullIcon = $('pullIcon');
    var timer = null, checking = false, attempts = 0;

    $('returnPath').textContent = returnUrl;

    /* ---- connectivity probe (XHR: works in every browser) ---- */
    function serverProbe(cb) {   // cb(online, reason)
      var x = new XMLHttpRequest(), done = false;

      function finish(v, why) {
        if (!done) {
          done = true;
          cb(v, why || '');
        }
      }

      // format=json is honored even when the Accept header is ignored (see mime.disable.accept.header.userAgents)
      var sep = statusUrl.indexOf('?') > -1 ? '&' : '?';
      x.open('GET', statusUrl + sep + 'format=json&_=' + new Date().getTime(), true);
      x.setRequestHeader('Accept', 'application/json');
      x.timeout = TIMEOUT_MS;

      x.onload = function () {
        if (x.status === 200) {
          var d;
          try {
            d = JSON.parse(x.responseText);
          } catch (e) {
            finish(false, 'Status endpoint returned non-JSON (HTTP 200): probably redirected to login. Make /connectivity/** public.');
            return;
          }
          finish(d.online === true, d.online === true ? '' : 'Server has no internet' + (d.detail ? ' (' + d.detail + ')' : ''));
        } else {
          finish(false, 'Status endpoint returned HTTP ' + x.status + (x.status === 401 || x.status === 403 ? ' (blocked by security rules)' : ''));
        }
      };
      x.ontimeout = function () {
        finish(false, 'Status check timed out');
      };
      x.onerror = function () {
        finish(false, 'Cannot reach the server');
      };
      x.onabort = function () {
        finish(false, 'Status check aborted');
      };
      try {
        x.send();
      } catch (e) {
        finish(false, 'Cannot reach the server');
      }
    }

    /* ---- browser-side probe: can THIS browser reach the internet? ---- */
    function clientProbe(cb) {   // cb(ok, reason)
      if (navigator.onLine === false) {
        cb(false, 'Browser reports no network connection');
        return;
      }
      if (!REQUIRE_CLIENT_PROBE || !window.fetch) {
        cb(true, '');
        return;
      }
      var pending = CLIENT_PROBE_URLS.length, done = false;

      function fail() {
        pending--;
        if (!done && pending === 0) {
          done = true;
          cb(false, 'Browser cannot reach the internet');
        }
      }

      CLIENT_PROBE_URLS.forEach(function (u) {
        var ctl = window.AbortController ? new AbortController() : null;
        var t = setTimeout(function () {
          if (ctl) {
            ctl.abort();
          }
        }, CLIENT_PROBE_TIMEOUT_MS);
        var sep = u.indexOf('?') > -1 ? '&' : '?';
        fetch(u + sep + '_=' + new Date().getTime(), {
          mode: 'no-cors',
          cache: 'no-store',
          signal: ctl ? ctl.signal : undefined
        }).then(function () {
          clearTimeout(t);
          if (!done) {
            done = true;
            cb(true, '');
          }
        }, function () {
          clearTimeout(t);
          fail();
        });
      });
    }

    /* ---- combined probe: online only if the browser AND the server both say so ---- */
    function probe(cb) {   // cb(online, reason)
      clientProbe(function (ok, why) {
        if (!ok) {
          cb(false, why);
          return;
        }
        serverProbe(cb);
      });
    }

    /* ---- UI state ---- */
    function setState(s) {
      card.setAttribute('data-state', s);
      chipText.textContent = s === 'online' ? 'Back online' : (s === 'checking' ? 'Checking connection…' : 'Offline');
    }

    function restartBar() {
      bar.style.webkitAnimation = 'none';
      bar.style.animation = 'none';
      bar.style.width = '0';
      void bar.offsetWidth; // force reflow so the animation restarts
      bar.style.webkitAnimation = 'fill ' + POLL_MS + 'ms linear forwards';
      bar.style.animation = 'fill ' + POLL_MS + 'ms linear forwards';
    }

    function stopBar() {
      bar.style.webkitAnimation = 'none';
      bar.style.animation = 'none';
      bar.style.width = '0';
    }

    function ripple(e) {
      var r = btn.getBoundingClientRect();
      var size = Math.max(r.width, r.height);
      var cx = (e && e.clientX) ? e.clientX - r.left : r.width / 2;
      var cy = (e && e.clientY) ? e.clientY - r.top : r.height / 2;
      var s = document.createElement('span');
      s.className = 'ripple';
      s.style.width = s.style.height = size / 2 + 'px';
      s.style.left = (cx - size / 4) + 'px';
      s.style.top = (cy - size / 4) + 'px';
      btn.appendChild(s);
      setTimeout(function () {
        if (s.parentNode) {
          s.parentNode.removeChild(s);
        }
      }, 650);
    }

    /* ---- main loop ---- */
    var CONFIRMS_NEEDED = 3;      // consecutive "online" answers required before redirecting
    var CONFIRM_DELAY_MS = 1200;  // spacing between confirmation checks
    var LOOP_WINDOW_MS = 20000;   // if we redirect and land back here within this window, it's a loop
    var STORE_KEY = 'noInternetRedirectAt';
    var okStreak = 0, manual = false;

    function storeGet() {
      try {
        return parseInt(window.sessionStorage.getItem(STORE_KEY) || '0', 10) || 0;
      } catch (e) {
        return 0;
      }
    }

    function storeSet(v) {
      try {
        window.sessionStorage.setItem(STORE_KEY, String(v));
      } catch (e) { /* storage unavailable */
      }
    }

    function recentlyBounced() {
      return (new Date().getTime() - storeGet()) < LOOP_WINDOW_MS;
    }

    function showOffline(msg) {
      setState('offline');
      btn.disabled = false;
      btn.className = 'btn';
      btnText.textContent = 'Retry Now';
      statusLine.textContent = msg + ' · next check in ' + (POLL_MS / 1000) + 's…';
      restartBar();
      timer = setTimeout(checkNow, POLL_MS);
    }

    function checkNow(e) {
      if (checking) {
        return;
      }
      if (e && e.type === 'click') {
        manual = true;
        ripple(e);
      }
      checking = true;
      clearTimeout(timer);
      stopBar();
      attempts++;
      // only flip the chip to "Checking" on the first / manual / confirming check, so automatic polls don't flicker
      if (manual || attempts === 1 || okStreak > 0) {
        setState('checking');
      }
      btn.disabled = true;
      btn.className = 'btn is-checking';
      btnText.textContent = 'Checking…';
      statusLine.textContent = okStreak > 0
        ? 'Verifying connection (' + okStreak + '/' + CONFIRMS_NEEDED + ')…'
        : 'Contacting server…';

      probe(function (online, reason) {
        checking = false;
        $('attempts').textContent = attempts;
        $('lastCheck').textContent = new Date().toLocaleTimeString([], {
          hour: '2-digit',
          minute: '2-digit',
          second: '2-digit'
        });

        if (!online) {
          okStreak = 0;
          manual = false;
          showOffline(reason ? reason : 'Still offline');
          return;
        }

        okStreak++;
        if (okStreak < CONFIRMS_NEEDED) {
          // do NOT show "Back online" yet: confirm several times in a row first
          timer = setTimeout(checkNow, CONFIRM_DELAY_MS);
          return;
        }

        if (!manual && recentlyBounced()) {
          // Status endpoint says online, but the app sent us straight back here: the server-side
          // checks disagree. Don't auto-redirect (that is what caused the flicker loop).
          okStreak = 0;
          showOffline('Status check says online but the app still reports offline. Press Retry Now to try again');
          return;
        }

        okStreak = 0;
        manual = false;
        setState('online');
        $('title').textContent = 'Back Online';
        $('message').textContent = 'Connection restored. Taking you back to where you were…';
        btnText.textContent = 'Redirecting…';
        btn.className = 'btn is-checking';
        statusLine.textContent = 'Redirecting…';
        storeSet(new Date().getTime());
        setTimeout(function () {
          window.location.replace(returnUrl);
        }, 800);
      });
    }

    btn.addEventListener('click', checkNow);
    window.addEventListener('online', function () {
      checkNow();
    });
    window.addEventListener('offline', function () {
      okStreak = 0;
    });
    document.addEventListener('visibilitychange', function () {
      if (!document.hidden) {
        checkNow();
      }
    });

    /* ---- touch: pull down to retry ---- */
    var startY = 0, dy = 0, pulling = false;

    function resetPull() {
      card.className = card.className.replace(' dragging', '');
      card.style.webkitTransform = card.style.transform = '';
      pull.style.opacity = '0';
      pull.style.webkitTransform = pull.style.transform = 'translate(-50%, -60px)';
    }

    document.addEventListener('touchstart', function (ev) {
      var top = window.pageYOffset || document.documentElement.scrollTop || 0;
      pulling = (top <= 0 && !checking && ev.touches.length === 1);
      if (pulling) {
        startY = ev.touches[0].clientY;
        dy = 0;
      }
    }, {passive: true});

    document.addEventListener('touchmove', function (ev) {
      if (!pulling) {
        return;
      }
      dy = ev.touches[0].clientY - startY;
      if (dy <= 0) {
        dy = 0;
        resetPull();
        return;
      }
      var eased = Math.min(dy * 0.45, 70);
      if (card.className.indexOf('dragging') < 0) {
        card.className += ' dragging';
      }
      card.style.webkitTransform = card.style.transform = 'translateY(' + (eased * 0.5) + 'px)';
      pull.style.opacity = String(Math.min(dy / PULL_TRIGGER, 1));
      pull.style.webkitTransform = pull.style.transform = 'translate(-50%, ' + (eased - 40) + 'px)';
      pullIcon.style.webkitTransform = pullIcon.style.transform = 'rotate(' + (dy * 3) + 'deg)';
    }, {passive: true});

    function endPull() {
      if (!pulling) {
        return;
      }
      pulling = false;
      var fire = dy >= PULL_TRIGGER;
      resetPull();
      if (fire) {
        checkNow();
      }
    }

    document.addEventListener('touchend', endPull, {passive: true});
    document.addEventListener('touchcancel', endPull, {passive: true});

    checkNow();
  })();
</script>
</body>
</html>
