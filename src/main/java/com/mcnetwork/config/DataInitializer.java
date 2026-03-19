package com.mcnetwork.config;

import com.mcnetwork.model.Server;
import com.mcnetwork.repository.ServerRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataInitializer implements CommandLineRunner {

    private final ServerRepository serverRepository;

    @Override
    public void run(String... args) {
        if (serverRepository.count() == 0) {
            log.info("Initialisation des 12 serveurs MCNetwork...");

            List<Server> servers = List.of(
                buildServer("Paris-01",       "Île-de-France",        143, "10.0.1.1"),
                buildServer("Lyon-02",        "Auvergne-Rhône-Alpes", 90,  "10.0.2.1"),
                buildServer("Marseille-03",   "PACA",                 182, "10.0.3.1"),
                buildServer("Bordeaux-04",    "Nouvelle-Aquitaine",   60,  "10.0.4.1"),
                buildServer("Lille-05",       "Hauts-de-France",      110, "10.0.5.1"),
                buildServer("Nantes-06",      "Pays de la Loire",     40,  "10.0.6.1"),
                buildServer("Strasbourg-07",  "Grand Est",            75,  "10.0.7.1"),
                buildServer("Toulouse-08",    "Occitanie",            130, "10.0.8.1"),
                buildServer("Rennes-09",      "Bretagne",             55,  "10.0.9.1"),
                buildServer("Nice-10",        "Côte d'Azur",          98,  "10.0.10.1"),
                buildServer("Grenoble-11",    "Auvergne-Rhône-Alpes", 44,  "10.0.11.1"),
                buildServer("Montpellier-12", "Occitanie",            160, "10.0.12.1")
            );

            serverRepository.saveAll(servers);
            log.info("12 serveurs créés avec succès.");
        }
    }

    private Server buildServer(String name, String region, int players, String ip) {
        Server s = new Server();
        s.setName(name);
        s.setRegion(region);
        s.setPlayers(players);
        s.setMaxPlayers(200);
        s.setOnline(true);
        s.setIpAddress(ip);
        return s;
    }
}
