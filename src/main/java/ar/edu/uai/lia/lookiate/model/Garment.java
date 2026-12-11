package ar.edu.uai.lia.lookiate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

@Entity
@Table(name = "garments")
@Getter @Setter
@ToString
public class Garment {
    @Id
    private String garmentId;

    @Column(length = 10_000_000)
    private String garmentImg;

    private Date createdAt;
    private Float confidenceLevel;

    @JsonIgnore
    @ManyToOne
    @JoinColumn(name = "wardrobe_id")
    private Wardrobe wardrobe;

    @OneToMany(mappedBy = "garment", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.EAGER)
    private List<Tag> tags;

    /**
     * Reemplaza las etiquetas manteniendo la relación en los dos sentidos.
     * Tag es el dueño de la FK (garment_id): si no se le asigna la prenda, la
     * etiqueta se guarda suelta y la prenda vuelve sin tags. Además se modifica
     * la misma colección (no se reemplaza) por el orphanRemoval de Hibernate.
     */
    public void updateTags(List<Tag> newTags) {
        if (this.tags == null) {
            this.tags = new ArrayList<>();
        }
        this.tags.clear();
        if (newTags != null) {
            for (Tag tag : newTags) {
                tag.setGarment(this);
                this.tags.add(tag);
            }
        }
    }

    public void updateImage(String newImage) {
        this.garmentImg = newImage;
    }

    public void delete() {
    }
}
