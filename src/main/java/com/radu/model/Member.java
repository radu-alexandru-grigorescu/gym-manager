package com.radu.model;

import java.time.LocalDate;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;


@Entity
@Table(name = "members")
public class Member {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank
    @Size(max = 255)
    @Column(name = "family_name", nullable = false)
    private String familyName;

    @NotBlank
    @Size(max = 255)
    @Column(name = "personal_name", nullable = false)
    private String personalName;

    @NotBlank
    @Email
    @Size(max = 255)
    @Column(name = "email", nullable = false)
    private String email;

    @Size(max = 255)
	@Column(name = "phone")
    private String phone;

	@Column(name = "date_register")
	private LocalDate dateRegister;

    @Column(name = "id_subscription")
    private Long idSubscription;

	@Column(name = "date_start")
    private LocalDate dateStart;

	@Column(name = "date_end")
    private LocalDate dateEnd;

    @Size(max = 255)
	@Column(name = "observations")
    private String observations;

    // Getters and setters

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getFamilyName() {
        return familyName;
    }

    public void setFamilyName(String familyName) {
        this.familyName = familyName;
    }

    public String getPersonalName() {
        return personalName;
    }

    public void setPersonalName(String personalName) {
        this.personalName = personalName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public LocalDate getDateRegister() {
        return dateRegister;
    }

    public void setDateRegister(LocalDate dateRegister) {
        this.dateRegister = dateRegister;
    }

    public Long getIdSubscription() {
        return idSubscription;
    }

    public void setIdSubscription(Long idSubscription) {
        this.idSubscription = idSubscription;
    }

    public LocalDate getDateStart() {
        return dateStart;
    }

    public void setDateStart(LocalDate dateStart) {
        this.dateStart = dateStart;
    }

    public LocalDate getDateEnd() {
        return dateEnd;
    }

    public void setDateEnd(LocalDate dateEnd) {
        this.dateEnd = dateEnd;
    }

    public String getObservations() {
        return observations;
    }

    public void setObservations(String observations) {
        this.observations = observations;
    }

    @Override
    public String toString() {
        return "Member{" +
                "id=" + id +
                ", familyName='" + familyName + '\'' +
                ", personalName='" + personalName + '\'' +
                ", email='" + email + '\'' +
                ", phone='" + phone + '\'' +
                ", dateRegister=" + dateRegister +
                ", packageName='" + idSubscription + '\'' +
                ", dateStart=" + dateStart +
                ", dateEnd=" + dateEnd +
                ", observations='" + observations + '\'' +
                '}';
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        Member member = (Member) o;
        return Objects.equals(id, member.id) &&
                Objects.equals(familyName, member.familyName) &&
                Objects.equals(personalName, member.personalName) &&
                Objects.equals(email, member.email) &&
                Objects.equals(phone, member.phone) &&
                Objects.equals(dateRegister, member.dateRegister) &&
                Objects.equals(idSubscription, member.idSubscription) &&
                Objects.equals(dateStart, member.dateStart) &&
                Objects.equals(dateEnd, member.dateEnd) &&
                Objects.equals(observations, member.observations);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, familyName, personalName, email, phone, dateRegister, idSubscription, dateStart, dateEnd, observations);
    }
}
