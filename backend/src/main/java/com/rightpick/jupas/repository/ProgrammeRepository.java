package com.rightpick.jupas.repository;

import com.rightpick.jupas.entity.Programme;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface ProgrammeRepository extends JpaRepository<Programme, Integer> {
    Optional<Programme> findByJupasCode(String jupasCode);
    List<Programme> findByJupasCodeIn(List<String> jupasCodes);
}
