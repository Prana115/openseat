package io.github.prana115.openseat;

import io.github.prana115.openseat.Problems.NotFound;
import io.github.prana115.openseat.config.OpenSeatProperties;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

/**
 * Attendees have no account. Their link holds the registration id and an HMAC signature of it,
 * so we can check a link without storing it: a leaked database does not leak working links.
 */
@Component
public class TicketTokens {

    private final SecretKeySpec key;

    TicketTokens(OpenSeatProperties props) {
        this.key = new SecretKeySpec(props.tokenSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    public String issue(UUID registrationId) {
        return registrationId + "." + sign(registrationId);
    }

    /** Fails the same way for a malformed, forged or unknown link, so it gives nothing away. */
    public UUID verify(String token) {
        var parts = token.split("\\.", 2);
        try {
            var id = UUID.fromString(parts[0]);
            var given = parts.length == 2 ? parts[1] : "";
            // Constant-time comparison: how long it takes must not reveal how much was right.
            if (MessageDigest.isEqual(sign(id).getBytes(StandardCharsets.UTF_8), given.getBytes(StandardCharsets.UTF_8))) {
                return id;
            }
        } catch (IllegalArgumentException malformed) {
            // fall through
        }
        throw new NotFound("That registration does not exist.");
    }

    private String sign(UUID id) {
        try {
            var mac = Mac.getInstance("HmacSHA256");
            mac.init(key);
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(id.toString().getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }
}
