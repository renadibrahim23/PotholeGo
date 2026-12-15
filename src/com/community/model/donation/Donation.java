package com.community.model.donation;
import java.time.LocalDate;
import java.util.Map;

import com.community.template.ReceiptDocumentGenerator;
import com.community.model.lookup.DonationType;
import com.community.model.user.User;

public abstract class Donation {
    // MORSI TODO
    // fetch the last valid id from postgres db when its implemented
    // instead of using a runtime counter
    private static int serialCounter = 0;

    protected int id;
    protected LocalDate date;
    protected User donor;
    protected Campaign campaign;
    protected DonationType type;

    public Donation(User donor, Campaign campaign){
        this.id = serialCounter++;
        this.date = LocalDate.now();
        this.donor = donor;
        this.campaign = campaign;
    }

    public abstract boolean process();
    public abstract String getReceiptDetails();
    public abstract double getAmount();

    public String generateReceipt() {
        return new ReceiptDocumentGenerator().generate(Map.of("donation", this));
    }

    public static int getSerialCounter() {
        return serialCounter;
    }

    public int getId() {
        return id;
    }

    public LocalDate getDate() {
        return date;
    }

    public User getDonor() {
        return donor;
    }

    public Campaign getCampaign() {
        return campaign;
    }

    public DonationType getType() {
        return type;
    }

    public static void setSerialCounter(int serialCounter) {
        Donation.serialCounter = serialCounter;
    }

    public void setId(int id) {
        this.id = id;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public void setDonor(User donor) {
        this.donor = donor;
    }

    public void setCampaign(Campaign campaign) {
        this.campaign = campaign;
    }

    public void setType(DonationType type) {
        this.type = type;
    }
}
