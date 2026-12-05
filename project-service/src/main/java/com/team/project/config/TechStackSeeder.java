package com.team.project.config;

import com.team.project.entity.TechCategory;
import com.team.project.entity.TechStack;
import com.team.project.repository.TechStackRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class TechStackSeeder implements ApplicationRunner {

    private final TechStackRepository techStackRepository;

    private static final List<SeedEntry> DEFAULT_STACKS = List.of(
            new SeedEntry("Java", TechCategory.LANGUAGE),
            new SeedEntry("Python", TechCategory.LANGUAGE),
            new SeedEntry("TypeScript", TechCategory.LANGUAGE),
            new SeedEntry("JavaScript", TechCategory.LANGUAGE),
            new SeedEntry("C#", TechCategory.LANGUAGE),
            new SeedEntry("Go", TechCategory.LANGUAGE),
            new SeedEntry("Spring Boot", TechCategory.FRAMEWORK),
            new SeedEntry("JavaFX", TechCategory.FRAMEWORK),
            new SeedEntry("React", TechCategory.FRAMEWORK),
            new SeedEntry("Angular", TechCategory.FRAMEWORK),
            new SeedEntry("Vue.js", TechCategory.FRAMEWORK),
            new SeedEntry("Node.js", TechCategory.FRAMEWORK),
            new SeedEntry("Django", TechCategory.FRAMEWORK),
            new SeedEntry("PostgreSQL", TechCategory.DATABASE),
            new SeedEntry("MySQL", TechCategory.DATABASE),
            new SeedEntry("MongoDB", TechCategory.DATABASE),
            new SeedEntry("Redis", TechCategory.DATABASE),
            new SeedEntry("Docker", TechCategory.DEVOPS),
            new SeedEntry("Kubernetes", TechCategory.DEVOPS),
            new SeedEntry("GitHub Actions", TechCategory.DEVOPS),
            new SeedEntry("AWS", TechCategory.CLOUD),
            new SeedEntry("Azure", TechCategory.CLOUD),
            new SeedEntry("Git", TechCategory.TOOL),
            new SeedEntry("Maven", TechCategory.TOOL)
    );

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        int inserted = 0;
        for (SeedEntry entry : DEFAULT_STACKS) {
            if (!techStackRepository.existsByNameIgnoreCase(entry.name())) {
                techStackRepository.save(TechStack.builder()
                        .name(entry.name())
                        .category(entry.category())
                        .build());
                inserted++;
            }
        }
        if (inserted > 0) {
            log.info("Seeded {} default tech stacks into project_db", inserted);
        }
    }

    private record SeedEntry(String name, TechCategory category) {
    }
}
