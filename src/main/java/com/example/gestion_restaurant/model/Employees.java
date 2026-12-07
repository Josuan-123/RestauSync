package com.example.gestion_restaurant.model;

public class Employees {
    private int id_employe;
    private String nom;
    private String prenom;
    private String role;
    private String email;

    public int getId() { return id_employe; }
    public void setId(int id) { this.id_employe = id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
}
