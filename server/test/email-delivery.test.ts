import test from 'node:test';
import assert from 'node:assert/strict';

process.env.DATABASE_URL ??= 'postgresql://rvh_test:rvh_test@127.0.0.1:5432/rvh_test';
const { escapeHtml, buildInvitationDeepLink } = await import('../src/services/email.js');

test('invitation email HTML escapes recipient-controlled content', () => {
  assert.equal(escapeHtml(`<script>alert("x")</script> & 'hello'`), '&lt;script&gt;alert(&quot;x&quot;)&lt;/script&gt; &amp; &#39;hello&#39;');
});

test('invitation email HTML leaves ordinary school names readable', () => {
  assert.equal(escapeHtml('Kasambya Primary School'), 'Kasambya Primary School');
});


test('invitation deep links preserve URL-safe tokens and encode reserved characters', () => {
  assert.equal(buildInvitationDeepLink('Abc_123-xyz'), 'rvhedu://invite?token=Abc_123-xyz');
  assert.equal(buildInvitationDeepLink('a+b/c='), 'rvhedu://invite?token=a%2Bb%2Fc%3D');
});
