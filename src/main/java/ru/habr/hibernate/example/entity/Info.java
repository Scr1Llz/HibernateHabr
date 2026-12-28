package ru.habr.hibernate.example.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.Hibernate;

@Entity
@Table(name = "infos")
@Getter
@Setter
@NoArgsConstructor
public class Info {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "image_url", length = 512)
    private String imageUrl;

    @Column(name = "full_text_url", length = 512)
    private String fullTextUrl;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publication_id", nullable = false, unique = true)
    private Publication publication;

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }

        if (o == null ||
                Hibernate.getClassLazy(this) != Hibernate.getClassLazy(o)) {
            return false;
        }

        Info info = (Info) o;
        return id != null && id.equals(info.id);
    }

    @Override
    public int hashCode() {
        return Hibernate.getClassLazy(this).hashCode();
    }
}
