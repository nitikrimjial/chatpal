package com.chatpal.email;

/** The look all of ChatPal's emails share. */
public final class EmailPage {

    private EmailPage() {
    }

    /** Both are HTML: escape anything a person typed. Mail programs understand little CSS, and only inside the tags. */
    public static String of(String title, String body) {
        return "<!DOCTYPE html><html lang=\"en\"><body style=\"margin:0;padding:24px;background:#d6e8f4\">"
                + "<div style=\"max-width:480px;margin:0 auto;padding:28px 32px;background:#ffffff;border-radius:16px;"
                + "font-family:'Segoe UI',Arial,sans-serif;font-size:16px;line-height:1.5;color:#17324d\">"
                + "<p style=\"margin:0 0 20px;font-size:20px;font-weight:bold\">ChatPal</p>"
                + "<h1 style=\"margin:0 0 12px;font-size:22px\">" + title + "</h1>" + body + "</div></body></html>";
    }
}
