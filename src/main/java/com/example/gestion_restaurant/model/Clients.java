package com.example.gestion_restaurant.model;

public class Clients {
    private int id_client;
    private String nom;
    private String prenom;
    private String email;
    private String telephone;

    public int getId() { return id_client; }
    public void setId(int id) { this.id_client = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }
}
