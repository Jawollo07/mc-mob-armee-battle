package de.jawollo07.mab.mob;

public class MobEntry {
    private final int numericId;
    private final String minecraftId;
    private final String name;
    private int amount;

    public MobEntry(int numericId, String minecraftId, String name, int amount) {
        this.numericId = numericId;
        this.minecraftId = minecraftId;
        this.name = name;
        this.amount = amount;
    }

    public int getNumericId() { return numericId; }
    public String getMinecraftId() { return minecraftId; }
    public String getName() { return name; }
    public int getAmount() { return amount; }

    public void setAmount(int amount) {
        if (amount < 0) throw new IllegalArgumentException("amount darf nicht negativ sein");
        this.amount = amount;
    }

    public void addAmount(int add) {
        if (add < 0) throw new IllegalArgumentException("add darf nicht negativ sein");
        amount += add;
    }
}
