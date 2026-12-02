<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<!doctype html>
<html lang="fr"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>Patients · Patient</title>
<%@ include file="styles.jspf" %>
</head>
<body data-base="${pageContext.request.contextPath}" data-page="patients" data-qr-base="${qrCodeBaseUrl}">
<header class="topbar"><div class="brand"><span class="brand-mark" aria-hidden="true">+</span> Patient</div><div class="right"><span class="muted role-label">Administration</span><button id="logout" type="button" disabled>Se déconnecter</button></div></header>
<main class="shell">
    <div class="page-heading"><div><span class="eyebrow">Dossiers patients</span><h1>Vos patients</h1><p class="muted">Gardez les coordonnées et les informations de vos patients à jour.</p></div><button id="add" class="primary" type="button" disabled>+ Ajouter un patient</button></div>
    <div id="message" class="notice" role="status" aria-live="polite" hidden></div>
    <section class="card" aria-label="Liste des patients">
        <div class="toolbar"><label for="search" class="muted" style="margin:0">Rechercher</label><input class="search" id="search" type="search" placeholder="Nom, e-mail ou téléphone" aria-label="Rechercher des patients"><span class="count" id="count" aria-live="polite">Chargement…</span><button id="refresh" type="button" disabled>Actualiser</button></div>
        <div class="table-wrap"><table><thead><tr><th scope="col">Patient</th><th scope="col">E-mail</th><th scope="col">Téléphone</th><th scope="col">Actions</th></tr></thead><tbody id="rows"></tbody></table></div>
        <div id="empty" class="empty" role="status">Chargement des dossiers patients…</div>
    </section>
    <noscript><p class="notice error">Veuillez activer JavaScript pour gérer les patients.</p></noscript>
</main>
<dialog id="editor" aria-labelledby="editor-title">
    <div class="dialog-heading"><h2 id="editor-title">Ajouter un patient</h2><button type="button" class="close" data-close="editor" aria-label="Fermer le formulaire patient">×</button></div>
    <p id="editor-description" class="muted fine">Créez un compte patient et renseignez ses coordonnées.</p>
    <div id="form-message" class="notice error" role="alert" hidden></div>
    <form id="patient-form" method="post" action="${pageContext.request.contextPath}/admin/patients/create">
        <div class="form-grid">
            <div class="field"><label for="nom">Nom</label><input name="nom" id="nom" autocomplete="family-name" maxlength="50" required></div>
            <div class="field"><label for="prenom">Prénom</label><input name="prenom" id="prenom" autocomplete="given-name" maxlength="50" required></div>
            <div class="field full"><label for="patient-email">Adresse e-mail</label><input name="email" id="patient-email" type="email" autocomplete="email" maxlength="255" required></div>
            <div class="field"><label for="dateNaissance">Date de naissance <span class="muted">(facultatif)</span></label><input name="dateNaissance" id="dateNaissance" type="date" autocomplete="bday"></div>
            <div class="field"><label for="numero">Téléphone <span class="muted">(facultatif)</span></label><input name="numero" id="numero" type="tel" autocomplete="tel" maxlength="50"></div>
            <div class="field full" id="password-field"><label for="new-password">Mot de passe initial</label><input name="password" id="new-password" type="password" autocomplete="new-password" minlength="12" maxlength="1024" required><p class="fine">Au moins 12 caractères.</p></div>
        </div>
        <div class="dialog-actions"><button type="button" data-close="editor">Annuler</button><button class="primary" id="save" type="submit">Créer le patient</button></div>
    </form>
</dialog>
<dialog id="details" aria-labelledby="details-title"><div class="dialog-heading"><h2 id="details-title">Détails du patient</h2><button class="close" data-close="details" type="button" aria-label="Fermer les détails du patient">×</button></div><dl id="patient-details"></dl>
<section class="patient-qr" aria-labelledby="qr-title">
    <h3 id="qr-title">QR code du patient</h3>
    <p id="qr-status" class="muted fine" role="status" aria-live="polite"></p>
    <div id="qr-image"></div>
    <a id="qr-link" target="_blank" rel="noopener noreferrer" hidden>Ouvrir l’image du QR code</a>
</section><div class="dialog-actions"><button type="button" data-close="details">Fermer</button></div></dialog>
<dialog id="confirmation" aria-labelledby="delete-title"><h2 id="delete-title">Supprimer ce patient ?</h2><p id="delete-description"></p><p class="muted fine">Cette action supprime définitivement le compte du patient. Elle est irréversible.</p><div id="delete-message" class="notice error" role="alert" hidden></div><div class="dialog-actions"><button id="cancel-delete" type="button" data-close="confirmation">Annuler</button><button class="primary danger" id="confirm-delete" type="button">Supprimer le patient</button></div></dialog>
<%@ include file="client.jspf" %>
<script>
const $ = id => document.getElementById(id);
const form = $('patient-form');
let patients = [], editingId = null, deletingId = null, busy = false;
const today = new Date();
$('dateNaissance').max = [today.getFullYear(), String(today.getMonth()+1).padStart(2,'0'), String(today.getDate()).padStart(2,'0')].join('-');
function setBusy(value) {
    busy = value;
    for (const id of ['add','refresh','logout','save','confirm-delete','cancel-delete']) $(id).disabled = value;
    document.querySelectorAll('[data-close]').forEach(button => button.disabled = value);
    document.querySelectorAll('#rows button').forEach(button => button.disabled = value);
}
document.querySelectorAll('[data-close]').forEach(button => button.addEventListener('click', () => $(button.dataset.close).close()));
for (const id of ['editor','confirmation']) $(id).addEventListener('cancel', event => { if (busy) event.preventDefault(); });
function render() {
    const query = $('search').value.trim().toLocaleLowerCase();
    const visible = patients.filter(p => [p.nom,p.prenom,p.email,p.numero].some(value => (value || '').toLocaleLowerCase().includes(query)));
    $('rows').replaceChildren();
    $('count').textContent = query ? visible.length + ' sur ' + patients.length + ' patients' : patients.length + ' patient' + (patients.length === 1 ? '' : 's');
    $('empty').hidden = visible.length > 0;
    $('empty').textContent = patients.length ? 'Aucun patient ne correspond à votre recherche.' : 'Aucun patient pour le moment. Ajoutez votre premier patient pour commencer.';
    for (const patient of visible) {
        const row = document.createElement('tr');
        const name = document.createElement('td');
        const strong = document.createElement('strong'); strong.textContent = patient.prenom + ' ' + patient.nom;
        const id = document.createElement('small'); id.textContent = 'Patient #' + patient.id;
        name.append(strong,id); row.append(name);
        for (const value of [patient.email, patient.numero || '—']) {
            const cell = document.createElement('td'); cell.textContent = value; row.append(cell);
        }
        const actions = document.createElement('td');
        const group = document.createElement('div'); group.className = 'actions';
        for (const [label, action] of [['Voir',showDetails],['Modifier',openEditor],['Supprimer',askDelete]]) {
            const button = document.createElement('button'); button.type = 'button'; button.textContent = label;
            button.setAttribute('aria-label', label + ' ' + patient.prenom + ' ' + patient.nom);
            button.disabled = busy;
            if (label === 'Supprimer') button.className = 'danger';
            button.addEventListener('click', () => action(patient)); group.append(button);
        }
        actions.append(group); row.append(actions); $('rows').append(row);
    }
}
async function reload() { patients = await api('/admin/patients'); render(); }
function openEditor(patient = null) {
    editingId = patient ? patient.id : null; form.reset(); notice($('form-message'), '');
    $('editor-title').textContent = patient ? 'Modifier le patient' : 'Ajouter un patient';
    $('editor-description').textContent = patient ? 'Modifiez les informations du patient. Son mot de passe reste inchangé.' : 'Créez un compte patient et renseignez ses coordonnées.';
    $('save').textContent = patient ? 'Enregistrer les modifications' : 'Créer le patient';
    $('password-field').hidden = !!patient; $('new-password').required = !patient; $('new-password').disabled = !!patient;
    if (patient) for (const key of ['nom','prenom','email','dateNaissance','numero']) form.elements[key].value = patient[key] || '';
    $('editor').showModal();
}
function showDetails(patient) {
    $('patient-details').replaceChildren();
    for (const [label,value] of [['Identifiant',patient.id],['Prénom',patient.prenom],['Nom',patient.nom],['E-mail',patient.email],['Téléphone',patient.numero],['Date de naissance',patient.dateNaissance ? new Intl.DateTimeFormat('fr-FR').format(new Date(patient.dateNaissance + 'T00:00:00')) : null]]) {
        const term = document.createElement('dt'); term.textContent = label;
        const detail = document.createElement('dd'); detail.textContent = value || '—'; $('patient-details').append(term,detail);
    }
    showPatientQrCode(patient);
    $('details').showModal();
}
function showPatientQrCode(patient) {
    const container = $('qr-image');
    const status = $('qr-status');
    const link = $('qr-link');
    container.replaceChildren(); link.hidden = true; link.removeAttribute('href');
    status.hidden = false;
    status.textContent = 'Chargement du QR code…';
    const root = document.body.dataset.qrBase;
    if (!root) { status.textContent = 'QR code non disponible.'; return; }
    const url = root.replace(/\/+$/, '') + '/' + patient.id + '/qrcode/' + patient.id + '-qrcode.jpeg';
    const image = document.createElement('img');
    image.alt = 'QR code du patient ' + patient.prenom + ' ' + patient.nom;
    image.width = 240; image.height = 240; image.hidden = true;
    image.onload = () => {
        if (!image.isConnected) return;
        image.hidden = false; status.hidden = true;
        link.href = url; link.hidden = false;
    };
    image.onerror = () => {
        if (!image.isConnected) return;
        image.hidden = true; link.hidden = true; status.hidden = false;
        status.textContent = 'QR code non disponible. L’image n’a pas encore été générée ou le serveur de fichiers est inaccessible.';
    };
    container.append(image);
    image.src = url;
}
function askDelete(patient) {
    deletingId = patient.id; notice($('delete-message'), '');
    $('delete-description').textContent = 'Supprimer ' + patient.prenom + ' ' + patient.nom + ' de votre liste de patients ?';
    $('confirmation').showModal(); $('cancel-delete').focus();
}
$('add').addEventListener('click', () => openEditor());
$('search').addEventListener('input', render);
$('refresh').addEventListener('click', async () => {
    setBusy(true); notice($('message'), '');
    try { await loadToken(); await reload(); } catch (error) { notice($('message'), error.message); }
    finally { setBusy(false); }
});
form.addEventListener('submit', async event => {
    event.preventDefault(); setBusy(true); notice($('form-message'), '');
    const values = Object.fromEntries(new FormData(form));
    if (editingId !== null) values.id = editingId;
    const isEdit = editingId !== null;
    try {
        await api('/admin/patients/' + (isEdit ? 'update' : 'create'), values);
        form.reset(); $('editor').close(); notice($('message'), isEdit ? 'Patient modifié.' : 'Patient créé.', false);
        try { await reload(); } catch (error) { notice($('message'), 'Les modifications ont été enregistrées, mais la liste n’a pas pu être actualisée. Cliquez sur Actualiser pour la recharger.'); }
    } catch (error) { notice($('form-message'), error.message); }
    finally { setBusy(false); }
});
$('confirm-delete').addEventListener('click', async () => {
    setBusy(true); notice($('delete-message'), '');
    try {
        await api('/admin/patients/delete', {id: deletingId});
        patients = patients.filter(patient => patient.id !== deletingId); render();
        $('confirmation').close(); notice($('message'), 'Patient supprimé.', false);
    } catch (error) { notice($('delete-message'), error.message); }
    finally { setBusy(false); }
});
$('logout').addEventListener('click', async () => {
    setBusy(true);
    try { await api('/auth/logout', {}); window.location.assign(base + '/login'); }
    catch (error) { notice($('message'), error.message); setBusy(false); }
});
(async () => {
    setBusy(true);
    try { await loadToken(); await reload(); }
    catch (error) { $('empty').textContent = 'Impossible de charger les dossiers patients. Cliquez sur Actualiser pour réessayer.'; $('count').textContent = 'Indisponible'; notice($('message'), error.message); }
    finally { setBusy(false); }
})();
</script>
</body></html>
