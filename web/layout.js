(() => {
  const bar = document.querySelector('.workspace-bar');
  const narrow = matchMedia('(max-width: 660px)');
  const choices = new Map();

  function setup(name, label) {
    const button = bar.querySelector('[aria-controls="workspace-' + name + '"]');
    function key() {
      const mobile = name === 'sidebar' && narrow.matches;
      return 'practice.layout.' + name + (mobile ? '.mobile' : '');
    }
    function render() {
      const id = key();
      if (!choices.has(id)) {
        let saved;
        try { saved = localStorage.getItem(id); } catch {}
        choices.set(id, saved == null ? name !== 'sidebar' || !narrow.matches : saved === 'open');
      }
      const open = choices.get(id);
      document.body.classList.toggle(name + '-collapsed', !open);
      button.setAttribute('aria-expanded', String(open));
      button.title = (open ? 'Collapse ' : 'Expand ') + label;
      button.setAttribute('aria-label', button.title);
    }
    button.addEventListener('click', () => {
      const id = key();
      const open = !choices.get(id);
      choices.set(id, open);
      try { localStorage.setItem(id, open ? 'open' : 'closed'); } catch {}
      render();
    });
    render();
    if (name === 'sidebar') narrow.addEventListener('change', render);
  }

  setup('sidebar', 'sidebar');
  setup('topbar', 'top bar');
  new ResizeObserver(() => {
    document.body.style.setProperty('--workspace-bar-height', bar.offsetHeight + 'px');
  }).observe(bar);
})();
