package com.algolevel.content.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "level_prerequisites")
public class LevelPrerequisiteEntity {

    @EmbeddedId private Id id;

    protected LevelPrerequisiteEntity() {}

    public LevelPrerequisiteEntity(UUID levelId, UUID prerequisiteLevelId) {
        this.id = new Id(levelId, prerequisiteLevelId);
    }

    public Id getId() {
        return id;
    }

    @Embeddable
    public static class Id implements Serializable {
        @Column(name = "level_id", nullable = false)
        private UUID levelId;

        @Column(name = "prerequisite_level_id", nullable = false)
        private UUID prerequisiteLevelId;

        protected Id() {}

        public Id(UUID levelId, UUID prerequisiteLevelId) {
            this.levelId = levelId;
            this.prerequisiteLevelId = prerequisiteLevelId;
        }

        public UUID getLevelId() {
            return levelId;
        }

        public UUID getPrerequisiteLevelId() {
            return prerequisiteLevelId;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Id other)) return false;
            return Objects.equals(levelId, other.levelId)
                    && Objects.equals(prerequisiteLevelId, other.prerequisiteLevelId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(levelId, prerequisiteLevelId);
        }
    }
}
