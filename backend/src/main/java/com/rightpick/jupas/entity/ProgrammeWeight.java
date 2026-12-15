package com.rightpick.jupas.entity;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

@Entity
@Table(name = "jupas_weights")
public class ProgrammeWeight {
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Column(name = "jupas_code", nullable = false, unique = true)
    private String jupasCode;

    private BigDecimal chi = BigDecimal.ONE;
    private BigDecimal eng = BigDecimal.ONE;
    @Column(name = "math_cp") private BigDecimal mathCp = BigDecimal.ONE;
    @Column(name = "ls_csd") private BigDecimal lsCsd = BigDecimal.ONE;
    @Column(name = "math_m1") private BigDecimal mathM1 = BigDecimal.ONE;
    @Column(name = "math_m2") private BigDecimal mathM2 = BigDecimal.ONE;
    private BigDecimal clit = BigDecimal.ONE;
    private BigDecimal liteng = BigDecimal.ONE;
    private BigDecimal chist = BigDecimal.ONE;
    private BigDecimal econ = BigDecimal.ONE;
    private BigDecimal ers = BigDecimal.ONE;
    private BigDecimal geog = BigDecimal.ONE;
    private BigDecimal hist = BigDecimal.ONE;
    private BigDecimal ths = BigDecimal.ONE;
    private BigDecimal bio = BigDecimal.ONE;
    private BigDecimal chem = BigDecimal.ONE;
    private BigDecimal phy = BigDecimal.ONE;

    @Column(name = "extra_weights_json", columnDefinition = "json")
    private String extraWeightsJson;

    public String getJupasCode() { return jupasCode; }

    public Map<String, Double> toSubjectWeightMap() {
        Map<String, Double> map = new LinkedHashMap<>();
        putIfPresent(map, "CHI", chi);
        putIfPresent(map, "ENG", eng);
        putIfPresent(map, "MATH_CP", mathCp);
        putIfPresent(map, "LS_CSD", lsCsd);
        putIfPresent(map, "MATH_M1", mathM1);
        putIfPresent(map, "MATH_M2", mathM2);
        putIfPresent(map, "CLIT", clit);
        putIfPresent(map, "LITENG", liteng);
        putIfPresent(map, "CHIST", chist);
        putIfPresent(map, "ECON", econ);
        putIfPresent(map, "ERS", ers);
        putIfPresent(map, "GEOG", geog);
        putIfPresent(map, "HIST", hist);
        putIfPresent(map, "THS", ths);
        putIfPresent(map, "BIO", bio);
        putIfPresent(map, "CHEM", chem);
        putIfPresent(map, "PHY", phy);
        if (extraWeightsJson != null && !extraWeightsJson.isBlank()) {
            try {
                Map<String, Double> extras = MAPPER.readValue(
                        extraWeightsJson, new TypeReference<Map<String, Double>>() {}
                );
                if (extras != null) {
                    extras.forEach((k, v) -> {
                        if (k != null && v != null) {
                            map.put(k.trim(), v);
                        }
                    });
                }
            } catch (Exception ignored) {
                // ignore malformed JSON
            }
        }
        return map;
    }

    private void putIfPresent(Map<String, Double> map, String key, BigDecimal val) {
        map.put(key, val != null ? val.doubleValue() : 1.0);
    }
}
