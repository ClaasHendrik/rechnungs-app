// Screenshot close-up. Without JavaScript the link simply opens the picture. Nothing is loaded from elsewhere.
(function () {
  var d = document.createElement('dialog');
  if (!d.showModal) return;
  d.className = 'lupe-box';
  d.innerHTML = '<form method="dialog"><button aria-label="Schließen">Schließen ✕</button></form><img alt="">';
  document.body.appendChild(d);
  var img = d.querySelector('img');
  document.addEventListener('click', function (e) {
    var a = e.target.closest('a[data-lupe]');
    if (a) { e.preventDefault(); var s = a.querySelector('img'); img.src = a.href; img.alt = s.alt; d.classList.toggle('tall', s.height > s.width); d.showModal(); return; }
    if (e.target === d || e.target === img) d.close();
  });
})();
