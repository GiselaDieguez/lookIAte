package ar.edu.uai.lia.lookiate.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import org.hibernate.annotations.Fetch;
import org.hibernate.annotations.FetchMode;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;


@Entity
@Table(name = "outfits")
@Getter @Setter
@ToString
public class Outfit {
    @Id
    private String outfitId;
    private String occasion;
    private String outfitStyle;
    private String weather;
    private Date createdAt;
    private Boolean isFavorite;
    private Integer likesCount = 0;
    private Boolean visibility;
    private String userId;

    // EAGER: el JSON se arma fuera de la transacción (open-in-view=false); con LAZY
    // GET /outfit/user/{id} y /outfit/public fallaban con LazyInitializationException.
    // SUBSELECT: carga las prendas en una consulta aparte y evita el conflicto con
    // Garment.tags (también EAGER) que daría MultipleBagFetchException.
    @ManyToMany(fetch = FetchType.EAGER)
    @Fetch(FetchMode.SUBSELECT)
    @JoinTable(
            name = "outfit_garments",
            joinColumns = @JoinColumn(name = "outfit_id"),
            inverseJoinColumns = @JoinColumn(name = "garment_id"))
    private List<Garment> garments;

    public void saveOutfit() {
    }

    public void deleteOutfit() {
    }

    public void markAsFavorite() {
        this.isFavorite = true;
    }

    public void getAlternative() {
    }

    public void markAsPrivate() {
        this.visibility = false;
    }

    @JsonIgnore
    public boolean isPublic() {
        return Boolean.TRUE.equals(visibility);
    }

    public void incrementLikes() {
        this.likesCount = (likesCount == null ? 0 : likesCount) + 1;
    }

    public void decrementLikes() {
        this.likesCount = Math.max(0, (likesCount == null ? 0 : likesCount) - 1);
    }

    /**
     * CU-009: copia independiente para otro usuario. Tiene id, dueño y relación outfit_garments
     * propios, arranca privada y sin likes; modificarla no afecta al outfit original.
     */
    public Outfit copyFor(String newOwnerId, String newOutfitId, Date now) {
        Outfit copy = new Outfit();
        copy.setOutfitId(newOutfitId);
        copy.setUserId(newOwnerId);
        copy.setCreatedAt(now);
        copy.setOccasion(occasion);
        copy.setOutfitStyle(outfitStyle);
        copy.setWeather(weather);
        copy.setIsFavorite(false);
        copy.setLikesCount(0);
        copy.setVisibility(false);
        copy.setGarments(garments == null ? new ArrayList<>() : new ArrayList<>(garments));
        return copy;
    }

}
