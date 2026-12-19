import { env } from '../config/env.js';

export type InvitationEmail = {
  to: string;
  schoolName: string;
  role: string;
  token: string;
  expiresAt: Date;
};

export function buildInvitationDeepLink(token: string): string {
  return `rvhedu://invite?token=${encodeURIComponent(token)}`;
}

export function escapeHtml(value: string): string {
  const entities: Record<string, string> = {
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '\"': '&quot;', "'": '&#39;'
  };
  return value.replace(/[&<>\"']/g, character => entities[character] ?? character);
}

export async function sendSchoolInvitationEmail(input: InvitationEmail): Promise<'accepted' | 'not_configured'> {
  const apiKey = env.RESEND_API_KEY;
  const fromAddress = env.EMAIL_FROM;
  if (!apiKey || !fromAddress) return 'not_configured';

  const brand = env.EMAIL_BRAND_NAME;
  const expiry = input.expiresAt.toISOString().replace('T', ' ').replace(/\.000Z$/, ' UTC');
  const safeSchool = escapeHtml(input.schoolName);
  const subjectSchool = input.schoolName.replace(/[\r\n]+/g, ' ').slice(0, 120);
  const safeRole = escapeHtml(input.role.replaceAll('_', ' '));
  const safeToken = escapeHtml(input.token);
  const html = `<!doctype html><html><body style="font-family:Arial,sans-serif;color:#18243a;line-height:1.6">
    <div style="max-width:560px;margin:24px auto;padding:24px;border:1px solid #e3eaf4;border-radius:16px">
      <h2 style="color:#102a56">${escapeHtml(brand)} school invitation</h2>
      <p>You have been invited to join <strong>${safeSchool}</strong> as <strong>${safeRole}</strong>.</p>
      <p><a href="${escapeHtml(buildInvitationDeepLink(input.token))}" style="display:inline-block;padding:12px 18px;background:#2457c5;color:#fff;text-decoration:none;border-radius:8px">Open invitation in RVH Edu</a></p>
      <p>If the app does not open, enter this one-time invitation token in RVH Edu:</p>
      <div style="padding:16px;background:#f1f5fb;border-radius:10px;font-family:monospace;font-size:18px;word-break:break-all">${safeToken}</div>
      <p>This token expires on <strong>${escapeHtml(expiry)}</strong> and can only be accepted once.</p>
      <p>Keep this token private. If you were not expecting this invitation, contact the school using a trusted contact method.</p>
      <p style="color:#64748b;font-size:12px">This is an automated message from ${escapeHtml(brand)}. Replies are not monitored.</p>
    </div></body></html>`;

  const response = await fetch('https://api.resend.com/emails', {
    method: 'POST',
    headers: { Authorization: `Bearer ${apiKey}`, 'Content-Type': 'application/json' },
    body: JSON.stringify({
      from: `${brand} <${fromAddress}>`,
      to: [input.to],
      subject: `Invitation to join ${subjectSchool} on ${brand}`,
      html
    }),
    signal: AbortSignal.timeout(8_000)
  });
  if (!response.ok) {
    // Never include provider response bodies: they may contain recipient or account details.
    throw new Error(`Invitation email provider returned HTTP ${response.status}`);
  }
  return 'accepted';
}
