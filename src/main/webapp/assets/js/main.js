(() => {
  const body = document.body;
  const themeButton = document.getElementById('theme-button');
  const savedTheme = localStorage.getItem('restaurant-theme');
  // Premium dark workspace by default; remember an explicit light theme choice.
  if (savedTheme !== 'light') body.classList.add('dark-theme');

  const syncTheme = () => {
    if (!themeButton) return;
    const dark = body.classList.contains('dark-theme');
    themeButton.setAttribute('aria-label', dark ? 'Activer le mode clair' : 'Activer le mode sombre');
    themeButton.setAttribute('title', dark ? 'Passer au mode clair' : 'Passer au mode sombre');
    themeButton.innerHTML = `<i class="${dark ? 'ri-sun-line' : 'ri-moon-line'}"></i>`;
  };
  syncTheme();
  themeButton?.addEventListener('click', () => {
    body.classList.toggle('dark-theme');
    localStorage.setItem('restaurant-theme', body.classList.contains('dark-theme') ? 'dark' : 'light');
    syncTheme();
  });

  const toggle = document.getElementById('nav-toggle');
  const nav = document.getElementById('primary-nav');
  toggle?.addEventListener('click', () => {
    const open = nav.classList.toggle('is-open');
    toggle.setAttribute('aria-expanded', String(open));
    toggle.innerHTML = `<i class="${open ? 'ri-close-line' : 'ri-menu-3-line'}"></i>`;
  });
  document.addEventListener('click', (event) => {
    if (nav?.classList.contains('is-open') && !nav.contains(event.target) && !toggle?.contains(event.target)) {
      nav.classList.remove('is-open');
      toggle?.setAttribute('aria-expanded', 'false');
      if (toggle) toggle.innerHTML = '<i class="ri-menu-3-line"></i>';
    }
  });

  const date = document.getElementById('current-date');
  if (date) date.textContent = new Intl.DateTimeFormat('fr-FR', {
    weekday: 'long', day: 'numeric', month: 'long', year: 'numeric'
  }).format(new Date());

  const successMessages = {
    created: ['Ajout réussi', 'Les informations ont été enregistrées.'],
    updated: ['Modification enregistrée', 'Les changements ont bien été appliqués.'],
    deleted: ['Suppression effectuée', 'L’élément a été retiré avec succès.']
  };
  const errorMessages = {
    invalid: ['Vérifiez les informations', 'Certains champs sont manquants ou invalides.'],
    not_found: ['Élément introuvable', 'Il a peut-être déjà été supprimé ou modifié.'],
    table_in_use: ['Action impossible', 'Cette table est encore liée à une commande ou une réservation.'],
    duplicate: ['Déjà enregistré', 'Un élément avec cette valeur existe déjà.'],
    db_unavailable: ['Base de données indisponible', 'Vérifiez la connexion à PostgreSQL puis réessayez.']
  };

  const notify = (icon, title, text) => {
    if (!window.Swal) return;
    window.Swal.mixin({
      toast: true,
      position: 'top-end',
      showConfirmButton: false,
      timer: 3600,
      timerProgressBar: true,
      customClass: { popup: 'restaurant-toast' }
    }).fire({ icon, title, text });
  };

  const params = new URLSearchParams(window.location.search);
  const success = params.get('success');
  const error = params.get('error');
  if (success && successMessages[success]) {
    document.querySelectorAll('.notice').forEach((notice) => notice.remove());
    notify('success', ...successMessages[success]);
    params.delete('success');
  } else if (error && errorMessages[error]) {
    document.querySelectorAll('.notice').forEach((notice) => notice.remove());
    notify(error === 'invalid' ? 'warning' : 'error', ...errorMessages[error]);
    params.delete('error');
  }
  if (success || error) {
    const query = params.toString();
    window.history.replaceState({}, document.title, window.location.pathname + (query ? `?${query}` : '') + window.location.hash);
  }

  document.querySelectorAll('form[data-confirm]').forEach((form) => {
    form.addEventListener('submit', async (event) => {
      if (form.dataset.confirmed === 'true') return;
      event.preventDefault();
      if (!window.Swal) {
        form.dataset.confirmed = 'true';
        form.requestSubmit(event.submitter);
        return;
      }
      const result = await window.Swal.fire({
        icon: 'warning',
        title: form.querySelector('input[name="action"]')?.value === 'delete'
          ? 'Confirmer la suppression ?'
          : form.querySelector('input[name="status"]')?.value === 'ANNULEE'
            ? 'Annuler cette commande ?'
            : 'Confirmer cette action ?',
        text: form.dataset.confirm,
        showCancelButton: true,
        confirmButtonText: form.querySelector('input[name="action"]')?.value === 'delete'
          ? 'Oui, supprimer'
          : form.querySelector('input[name="status"]')?.value === 'ANNULEE'
            ? 'Oui, annuler'
            : 'Oui, continuer',
        cancelButtonText: 'Garder',
        reverseButtons: true,
        focusCancel: true,
        customClass: { popup: 'restaurant-dialog' }
      });
      if (result.isConfirmed) {
        form.dataset.confirmed = 'true';
        form.requestSubmit(event.submitter);
      }
    });
  });

  document.querySelectorAll('[data-add-order-line]').forEach((button) => {
    button.addEventListener('click', () => {
      const template = document.getElementById('order-line-template');
      const list = document.getElementById('order-lines');
      if (template && list) list.append(template.content.cloneNode(true));
    });
  });
  document.addEventListener('click', (event) => {
    const remove = event.target.closest('[data-remove-order-line]');
    if (remove && document.querySelectorAll('.order-line').length > 1) remove.closest('.order-line')?.remove();
  });

  const orderLines = document.getElementById('order-lines');
  const estimate = document.getElementById('order-estimate');
  const updateEstimate = () => {
    if (!orderLines || !estimate) return;
    let total = 0;
    orderLines.querySelectorAll('.order-line').forEach((line) => {
      const selected = line.querySelector('.order-item-select')?.selectedOptions[0];
      const price = Number(selected?.dataset.price || 0);
      const quantity = Number(line.querySelector('.order-quantity')?.value || 0);
      total += price * quantity;
    });
    estimate.textContent = total > 0
      ? `${new Intl.NumberFormat('fr-MG', { maximumFractionDigits: 2 }).format(total)} MGA`
      : '—';
  };
  orderLines?.addEventListener('input', updateEstimate);
  orderLines?.addEventListener('change', updateEstimate);
  document.querySelector('[data-add-order-line]')?.addEventListener('click', updateEstimate);
  document.addEventListener('click', (event) => {
    if (event.target.closest('[data-remove-order-line]')) updateEstimate();
  });
  updateEstimate();
})();
