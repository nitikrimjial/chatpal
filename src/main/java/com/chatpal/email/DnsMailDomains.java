package com.chatpal.email;

import java.util.Hashtable;
import javax.naming.Context;
import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.directory.Attribute;
import javax.naming.directory.Attributes;
import javax.naming.directory.InitialDirContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Asks the internet's address book (DNS) whether a domain exists and accepts mail. */
class DnsMailDomains implements MailDomains {

    private static final Logger log = LoggerFactory.getLogger(DnsMailDomains.class);

    @Override
    public boolean canReceiveMail(String domain) {
        Hashtable<String, String> settings = new Hashtable<>();
        settings.put(Context.INITIAL_CONTEXT_FACTORY, "com.sun.jndi.dns.DnsContextFactory");
        settings.put("com.sun.jndi.dns.timeout.initial", "1500");
        settings.put("com.sun.jndi.dns.timeout.retries", "2");
        try {
            InitialDirContext dns = new InitialDirContext(settings);
            try {
                // The final dot keeps the computer's own network name from being added.
                Attributes found = dns.getAttributes(domain + ".", new String[] {"MX", "A", "AAAA"});
                Attribute mailServers = found.get("MX");
                // A single "." as mail server is how a domain says that it takes no mail.
                return mailServers == null ? found.size() > 0 : !mailServers.get().toString().endsWith(" .");
            } finally {
                dns.close();
            }
        } catch (NameNotFoundException e) {
            return false;
        } catch (NamingException e) {
            log.warn("Could not look up a mail domain", e);
            return true;
        }
    }
}
