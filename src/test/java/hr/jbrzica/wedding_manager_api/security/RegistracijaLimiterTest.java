package hr.jbrzica.wedding_manager_api.security;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RegistracijaLimiterTest {

    private final PrijavaLimiterTest.TestSat sat = new PrijavaLimiterTest.TestSat();

    @Test
    void cetvrtaRegistracijaSIsteAdreseUnutarSataJeOdbijena() {
        RegistracijaLimiter limiter = new RegistracijaLimiter(3, 20, sat);
        for (int i = 0; i < 3; i++) {
            limiter.provjeriIZapisi("1.2.3.4");
        }
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> limiter.provjeriIZapisi("1.2.3.4"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatusCode());
    }

    @Test
    void drugaAdresaNijeBlokirana() {
        RegistracijaLimiter limiter = new RegistracijaLimiter(3, 20, sat);
        for (int i = 0; i < 3; i++) {
            limiter.provjeriIZapisi("1.2.3.4");
        }
        assertDoesNotThrow(() -> limiter.provjeriIZapisi("5.6.7.8"));
    }

    @Test
    void nakonSatVremenaAdresaOpetMoze() {
        RegistracijaLimiter limiter = new RegistracijaLimiter(3, 20, sat);
        for (int i = 0; i < 3; i++) {
            limiter.provjeriIZapisi("1.2.3.4");
        }
        sat.pomakni(Duration.ofMinutes(61));
        assertDoesNotThrow(() -> limiter.provjeriIZapisi("1.2.3.4"));
    }

    @Test
    void dnevniLimitVrijediZaSveAdreseZajedno() {
        RegistracijaLimiter limiter = new RegistracijaLimiter(3, 5, sat);
        for (int i = 0; i < 5; i++) {
            limiter.provjeriIZapisi("10.0.0." + i);
        }
        ResponseStatusException e = assertThrows(ResponseStatusException.class,
                () -> limiter.provjeriIZapisi("10.0.0.99"));
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.getStatusCode());

        sat.pomakni(Duration.ofHours(25));
        assertDoesNotThrow(() -> limiter.provjeriIZapisi("10.0.0.99"));
    }

    @Test
    void odbijeniPokusajSeNeBroji() {
        RegistracijaLimiter limiter = new RegistracijaLimiter(1, 2, sat);
        limiter.provjeriIZapisi("1.2.3.4");
        assertThrows(ResponseStatusException.class, () -> limiter.provjeriIZapisi("1.2.3.4"));
        // Odbijeni pokušaj s 1.2.3.4 nije potrošio dnevni limit, pa druga adresa još može
        assertDoesNotThrow(() -> limiter.provjeriIZapisi("5.6.7.8"));
    }
}
