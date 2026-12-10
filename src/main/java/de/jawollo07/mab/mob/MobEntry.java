package de.jawollo07.mab.mob;

import java.util.Objects;

public final class MobEntry {
    private final int numericId;
    private final String minecraftId;
    private final String name;
    private long amount;

    public MobEntry(int numericId, String minecraftId, String name, long amount) {
        if (numericId < 0) throw new IllegalArgumentException("numericId darf nicht negativ sein");
        if (amount < 0) throw new IllegalArgumentException("amount darf nicht negativ sein");
        this.numericId = numericId;
        this.minecraftId = Objects.requireNonNull(minecraftId, "minecraftId");
        this.name = Objects.requireNonNull(name, "name");
        this.amount = amount;
    }

    public int getNumericId() { return numericId; }
    public String getMinecraftId() { return minecraftId; }
    public String getName() { return name; }
    public long getAmount() { return amount; }

    public void setAmount(long amount) {
        if (amount < 0) throw new IllegalArgumentException("amount darf nicht negativ sein");
        this.amount = amount;
    }

    public void addAmount(long add) {
        if (add < 0) throw new IllegalArgumentException("add darf nicht negativ sein");
        this.amount = Math.addExact(this.amount, add);
    }
}
