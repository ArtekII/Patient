<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!doctype html>
<html lang="fr">
<head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Connexion · Patient</title>
<%@ include file="styles.jspf" %>
</head>
<body data-base="${pageContext.request.contextPath}" data-page="login" data-denied="${accessDenied}">
<div class="login-layout">
    <aside class="login-aside">
        <div class="brand"><span class="brand-mark" aria-hidden="true">+</span> Patient</div>
        <div class="intro"><div class="accent-line"></div><h1>Bien soigner commence<br>par un bon suivi.</h1><p>Un espace simple pour gérer les informations de vos patients et organiser votre cabinet.</p></div>
        <div class="login-footer">Gestion des patients</div>
    </aside>
    <main class="login-main">
        <form class="login-form" id="login-form" method="post" action="${pageContext.request.contextPath}/auth/login">
            <span class="eyebrow">Accès administrateur</span><h1>Bienvenue</h1><p class="muted">Connectez-vous pour gérer vos patients.</p>
            <div id="message" class="notice error" role="alert" hidden></div>
            <div class="field"><label for="email">Adresse e-mail</label><input id="email" name="email" type="email" autocomplete="username" maxlength="255" required placeholder="vous@exemple.com"></div>
            <div class="field"><label for="password">Mot de passe</label><input id="password" name="password" type="password" autocomplete="current-password" maxlength="1024" required></div>
            <button class="primary" id="sign-in" type="submit" disabled>Préparation de la connexion…</button>
            <p class="fine">Utilisez le compte administrateur de votre cabinet.</p>
            <noscript><p class="notice error">Veuillez activer JavaScript pour vous connecter et gérer les patients.</p></noscript>
        </form>
    </main>
</div>
<%@ include file="client.jspf" %>
<script>
const form = document.getElementById('login-form');
const message = document.getElementById('message');
const submit = document.getElementById('sign-in');
if (document.body.dataset.denied === 'true') notice(message, 'Cet espace nécessite un compte administrateur. Veuillez vous connecter avec ce compte.');
async function prepare() {
    try { await loadToken(); submit.disabled = false; submit.textContent = 'Se connecter'; }
    catch (error) { notice(message, error.message + ' Actualisez cette page pour réessayer.'); submit.textContent = 'Connexion indisponible'; }
}
form.addEventListener('submit', async event => {
    event.preventDefault(); submit.disabled = true; submit.textContent = 'Connexion en cours…'; notice(message, '');
    try {
        const data = await api('/auth/login', {email: form.email.value, password: form.password.value});
        csrfToken = data.csrfToken;
        form.password.value = '';
        if (data.role !== 'ADMIN') {
            await api('/auth/logout', {});
            await loadToken();
            throw new Error('Cet espace nécessite un compte administrateur.');
        }
        window.location.assign(base + '/patients');
    } catch (error) {
        notice(message, error.message); form.password.value = ''; form.password.focus();
        submit.disabled = false; submit.textContent = 'Se connecter';
    }
});
prepare();
</script>
</body></html>
