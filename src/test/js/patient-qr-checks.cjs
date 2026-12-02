const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const page = fs.readFileSync('src/main/webapp/WEB-INF/views/patients.jsp', 'utf8');
const start = page.indexOf('function showPatientQrCode(patient)');
const end = page.indexOf('function askDelete(patient)', start);
assert(start >= 0 && end > start);
const nodes = {
    'qr-status': {hidden: false, textContent: ''},
    'qr-link': {hidden: true, removeAttribute(name) { delete this[name]; }},
    'qr-image': {
        children: [],
        replaceChildren() { for (const child of this.children) child.isConnected = false; this.children = []; },
        append(image) { this.children.push(image); image.isConnected = true; }
    }
};
const context = vm.createContext({
    $: id => nodes[id],
    document: {body: {dataset: {qrBase: 'http://cdn.local/patient/'}}, createElement: () => ({isConnected: false})}
});
vm.runInContext(page.slice(start,end), context);
vm.runInContext("showPatientQrCode({id: 2, prenom: 'Aina', nom: 'Rakoto'})", context);
let image = nodes['qr-image'].children[0];
assert.equal(image.src, 'http://cdn.local/patient/2/qrcode/2-qrcode.jpeg');
assert.equal(image.hidden, true);
image.onload();
assert.equal(image.hidden, false);
assert.equal(nodes['qr-link'].href, image.src);
assert.equal(nodes['qr-status'].hidden, true);
const oldImage = image;
vm.runInContext("showPatientQrCode({id: 3, prenom: 'Hery', nom: 'Rabe'})", context);
image = nodes['qr-image'].children[0];
oldImage.onload();
assert.equal(nodes['qr-link'].hidden, true);
image.onerror();
assert.equal(nodes['qr-status'].hidden, false);
assert.match(nodes['qr-status'].textContent, /non disponible/);
assert.equal(image.hidden, true);
assert.equal(nodes['qr-link'].hidden, true);
vm.runInContext("showPatientQrCode({id: 4, prenom: 'Mialy', nom: 'Andria'})", context);
image = nodes['qr-image'].children[0];
assert.equal(image.src, 'http://cdn.local/patient/4/qrcode/4-qrcode.jpeg');
image.onload();
assert.equal(nodes['qr-link'].hidden, false);
console.log('Fiche QR : URL CDN, chargement, affichage, image absente et changement de patient vérifiés.');
