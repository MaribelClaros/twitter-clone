// Applies the saved theme before the first paint, so a dark page never flashes white. It is a file and not an inline
// script because the Content Security Policy only runs scripts from this origin. src/features/theme/theme.ts owns
// the same key and rules, and its tests run this file to keep both in step
;(function () {
  var preference = null
  try {
    preference = localStorage.getItem('flock-theme')
  } catch {
    // Storage can be blocked, and then the page follows the system
  }
  var dark =
    preference === 'dark' ||
    (preference !== 'light' && window.matchMedia('(prefers-color-scheme: dark)').matches)
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
})()
