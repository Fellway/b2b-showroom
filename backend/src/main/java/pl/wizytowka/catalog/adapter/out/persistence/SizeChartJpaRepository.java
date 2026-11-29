package pl.wizytowka.catalog.adapter.out.persistence;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

interface SizeChartJpaRepository extends JpaRepository<SizeChartJpaEntity, UUID> {

    Optional<SizeChartJpaEntity> findByCategoryId(UUID categoryId);

    List<SizeChartJpaEntity> findByCategoryIdIn(Collection<UUID> categoryIds);
}
