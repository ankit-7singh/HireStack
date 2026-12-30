package com.hirestack.service;

/** Shared HTML and plain-text footer used by every HireStack notification. */
final class EmailFooter {
    static final String MARKER = "<!-- HIRESTACK_EMAIL_FOOTER -->";

    private EmailFooter() {
    }

    static String html() {
        return """
                <tr>
                  <td style="padding:24px 32px;background:#f9fafb;border-top:1px solid #e5e7eb;font-family:Arial,Helvetica,sans-serif;">
                    <p style="margin:0 0 8px;font-size:14px;color:#374151;">Regards,</p>
                    <p style="margin:0 0 12px;font-size:14px;font-weight:700;color:#111827;">HireStack Recruitment Team</p>
                    <p style="margin:0 0 12px;font-size:12px;line-height:1.6;color:#6b7280;">© HireStack 2027. All rights reserved | Built by Ankit Singh</p>
                    <p style="margin:0;font-size:11px;line-height:1.6;color:#6b7280;">This is an automated recruitment notification from HireStack. Please do not reply directly to this email.</p>
                  </td>
                </tr>
                """;
    }

    static String plainText() {
        return """
                Regards,
                HireStack Recruitment Team

                © HireStack 2027. All rights reserved | Built by Ankit Singh

                This is an automated recruitment notification from HireStack. Please do not reply directly to this email.
                """.strip();
    }
}
