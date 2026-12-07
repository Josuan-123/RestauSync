(() => {
  const loginForm = document.getElementById('login-form');
  const signupForm = document.getElementById('signup-form');
  const switchButton = document.getElementById('auth-switch');
  const title = document.getElementById('auth-title');
  const subtitle = document.getElementById('auth-subtitle');
  const prompt = document.getElementById('switch-prompt');
  switchButton?.addEventListener('click', () => {
    const showingSignup = signupForm.hidden;
    loginForm.hidden = showingSignup;
    signupForm.hidden = !showingSignup;
    title.textContent = showingSignup ? 'Bon retour parmi nous.' : 'Bienvenue à la maison.';
    subtitle.textContent = showingSignup ? 'Connectez-vous pour accéder à votre restaurant.' : 'Créez votre espace de gestion en quelques secondes.';
    prompt.textContent = showingSignup ? 'Déjà un compte ?' : 'Déjà membre de la maison ?';
    switchButton.textContent = showingSignup ? 'Se connecter' : 'Créer un compte';
  });
  document.querySelectorAll('[data-toggle-password]').forEach((button) => {
    button.addEventListener('click', () => {
      const input = document.getElementById(button.dataset.togglePassword);
      if (!input) return;
      input.type = input.type === 'password' ? 'text' : 'password';
      button.innerHTML = `<i class="${input.type === 'password' ? 'ri-eye-line' : 'ri-eye-off-line'}"></i>`;
      button.setAttribute('aria-label', input.type === 'password' ? 'Afficher le mot de passe' : 'Masquer le mot de passe');
    });
  });
  signupForm?.addEventListener('submit', (event) => {
    const password = document.getElementById('signup-password');
    const confirmation = document.getElementById('signup-confirm');
    if (password.value !== confirmation.value) {
      event.preventDefault();
      confirmation.setCustomValidity('Les deux mots de passe doivent correspondre.');
      confirmation.reportValidity();
      confirmation.addEventListener('input', () => confirmation.setCustomValidity(''), { once: true });
    }
  });
})();
