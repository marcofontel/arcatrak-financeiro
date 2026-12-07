package org.arcatrak.financeiro.integration.gestor;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Espelha o objeto "Cliente" da API do Gestor (so leitura, nunca persistido aqui). */
public class GestorCliente {
    private long id;
    private String name;
    private String document;
    private String personType;
    private String rg;
    private LocalDate birthDate;
    private String gender;
    private String email;
    private boolean active;
    private boolean blocked;
    private boolean negative;
    private Instant registeredAt;
    private int registrations;
    private GestorEndereco address;
    private List<GestorTelefone> phones;

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getDocument() { return document; }
    public void setDocument(String document) { this.document = document; }
    public String getPersonType() { return personType; }
    public void setPersonType(String personType) { this.personType = personType; }
    public String getRg() { return rg; }
    public void setRg(String rg) { this.rg = rg; }
    public LocalDate getBirthDate() { return birthDate; }
    public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
    public String getGender() { return gender; }
    public void setGender(String gender) { this.gender = gender; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }
    public boolean isBlocked() { return blocked; }
    public void setBlocked(boolean blocked) { this.blocked = blocked; }
    public boolean isNegative() { return negative; }
    public void setNegative(boolean negative) { this.negative = negative; }
    public Instant getRegisteredAt() { return registeredAt; }
    public void setRegisteredAt(Instant registeredAt) { this.registeredAt = registeredAt; }
    public int getRegistrations() { return registrations; }
    public void setRegistrations(int registrations) { this.registrations = registrations; }
    public GestorEndereco getAddress() { return address; }
    public void setAddress(GestorEndereco address) { this.address = address; }
    public List<GestorTelefone> getPhones() { return phones; }
    public void setPhones(List<GestorTelefone> phones) { this.phones = phones; }
}
