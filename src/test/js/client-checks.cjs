const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const source = fs.readFileSync('src/main/webapp/WEB-INF/views/client.jspf', 'utf8').replace(/<\/?script>/g, '');
const calls = [];
const context = vm.createContext({
    URLSearchParams,
    document: {body: {dataset: {base: '/Patients', page: 'login'}}},
    fetch: async (url, options) => {
        calls.push({url, options});
        return {ok: true, json: async () => ({success: true, data: {csrfToken: 'test-token'}})};
    }
});
(async () => {
    vm.runInContext(source, context);
    await vm.runInContext('loadToken()', context);
    await vm.runInContext("api('/auth/login', {email: 'admin@example.com', password: 'test-password'})", context);
    assert.equal(calls[0].url, '/Patients/auth/csrf');
    const {url, options} = calls[1];
    assert.equal(url, '/Patients/auth/login');
    assert.equal(options.method, 'POST');
    assert.equal(options.body.get('email'), 'admin@example.com');
    assert.equal(options.body.get('password'), 'test-password');
    assert.equal(options.body.get('csrfToken'), 'test-token');
    assert.equal(options.credentials, 'same-origin');
    console.log('Client: chargement CSRF et encodage du formulaire de connexion OK.');
})().catch(error => { console.error(error); process.exitCode = 1; });
