package dk.digitalidentity.os2fildeling.config.modules;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class EboksConfiguration {
    private boolean enabled = false;
    private String url = "http://post.internal-dns.dk/api/print";
}
