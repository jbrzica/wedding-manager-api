package hr.jbrzica.wedding_manager_api.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Ograničava registracije novih tvrtki dok je registracija otvorena:
 * najviše nekoliko na sat s iste IP adrese i najviše određen broj na dan ukupno.
 * Dnevni limit vrijedi bez obzira na broj adresa, pa netko s puno adresa i dalje
 * ne može poslati više od toliko mailova sa šiframa preko Breva.
 * Pamti se u memoriji kao i PrijavaLimiter; restart briše brojanje.
 */
@Component
public class RegistracijaLimiter {

    static final Duration SAT = Duration.ofHours(1);
    static final Duration DAN = Duration.ofDays(1);
    static final int MAX_ADRESA = 10_000;

    private final int maxPoAdresi;
    private final int maxNaDan;
    private final Clock sat;
    private final Map<String, Deque<Instant>> poAdresi = new HashMap<>();
    private final Deque<Instant> sve = new ArrayDeque<>();

    @Autowired
    public RegistracijaLimiter(@Value("${app.registracija.max-po-adresi-na-sat:3}") int maxPoAdresi,
                               @Value("${app.registracija.max-na-dan:20}") int maxNaDan) {
        this(maxPoAdresi, maxNaDan, Clock.systemUTC());
    }

    // Test podmeće svoj sat da ne mora čekati sat ili dan.
    RegistracijaLimiter(int maxPoAdresi, int maxNaDan, Clock sat) {
        this.maxPoAdresi = maxPoAdresi;
        this.maxNaDan = maxNaDan;
        this.sat = sat;
    }

    // Provjeri limite i, ako je sve u redu, zapiše pokušaj. Registracija je rijetka, pa je synchronized dovoljan.
    public synchronized void provjeriIZapisi(String adresa) {
        Instant sada = sat.instant();
        ocisti(sve, sada.minus(DAN));
        if (sve.size() >= maxNaDan) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Danas je napravljeno previše novih registracija. Pokušajte sutra.");
        }

        Deque<Instant> adresine = poAdresi.computeIfAbsent(adresa, a -> new ArrayDeque<>());
        ocisti(adresine, sada.minus(SAT));
        if (adresine.size() >= maxPoAdresi) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Previše registracija s ove adrese. Pokušajte ponovno za sat vremena.");
        }

        adresine.addLast(sada);
        sve.addLast(sada);
        if (poAdresi.size() > MAX_ADRESA) {
            pocistiStareAdrese(sada.minus(SAT));
        }
    }

    private void pocistiStareAdrese(Instant granica) {
        for (String kljuc : List.copyOf(poAdresi.keySet())) {
            Deque<Instant> lista = poAdresi.get(kljuc);
            ocisti(lista, granica);
            if (lista.isEmpty()) {
                poAdresi.remove(kljuc);
            }
        }
    }

    // Vremena su dodana redom, pa su najstarija uvijek na početku
    private static void ocisti(Deque<Instant> vremena, Instant granica) {
        while (!vremena.isEmpty() && !vremena.peekFirst().isAfter(granica)) {
            vremena.removeFirst();
        }
    }
}
