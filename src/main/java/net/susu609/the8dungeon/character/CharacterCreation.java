package net.susu609.the8dungeon.character;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public final class CharacterCreation {

    public static final int BASE_POINTS = 10;

    public static final int MAX_POSITIVE_TRAITS = 2;
    public static final int MAX_NEGATIVE_TRAITS = 2;
    public static final int MAX_TRAIT_REFUND = 6;
    private final Set<StarterItem> selectedItems = EnumSet.noneOf(StarterItem.class);
    private final Set<CharacterTrait> selectedTraits = EnumSet.noneOf(CharacterTrait.class);
    private CharacterClass selectedClass = CharacterClass.CLASSLESS;

    public CharacterClass getSelectedClass() {
        return selectedClass;
    }

    public static CharacterCreation fromSelections(
            CharacterClass characterClass,
            Set<StarterItem> items,
            Set<CharacterTrait> traits
    ) {
        CharacterCreation creation = new CharacterCreation();

        creation.setSelectedClass(characterClass);
        creation.selectedItems.addAll(items);
        creation.selectedTraits.addAll(traits);

        return creation;
    }

    public boolean isValid() {
        if (getRemainingPoints() < 0) return false;

        if (getPositiveTraitCount() > MAX_POSITIVE_TRAITS) {
            return false;
        }

        if (getNegativeTraitCount() > MAX_NEGATIVE_TRAITS) {
            return false;
        }

        if (getNegativeTraitRefund() > MAX_TRAIT_REFUND) {
            return false;
        }

        for (CharacterTrait first : selectedTraits) {
            for (CharacterTrait second : selectedTraits) {
                if (first.conflictsWith(second)) {
                    return false;
                }
            }
        }

        return true;
    }

    public int getEquipmentCost() {
        int total = 0;

        for (StarterItem item : selectedItems) {
            total += item.cost;
        }

        return total;
    }

    public int getPositiveTraitCost() {
        int total = 0;

        for (CharacterTrait trait : selectedTraits) {
            if (trait.isPositive()) {
                total += trait.cost;
            }
        }

        return total;
    }

    public int getNegativeTraitRefund() {
        int total = 0;

        for (CharacterTrait trait : selectedTraits) {
            if (trait.isNegative()) {
                total -= trait.cost;
            }
        }

        return total;
    }

    public int getTotalPoints() {
        return BASE_POINTS
                + selectedClass.creationBonus
                + getNegativeTraitRefund();
    }

    public int getSpentPoints() {
        return getEquipmentCost()
                + getPositiveTraitCost();
    }

    public int getRemainingPoints() {
        return getTotalPoints() - getSpentPoints();
    }

    public Set<StarterItem> getSelectedItems() {
        return Set.copyOf(selectedItems);
    }

    public boolean hasItem(StarterItem item) {
        return selectedItems.contains(item);
    }

    public boolean canSelectItem(StarterItem item) {
        return item != null
                && !hasItem(item)
                && getRemainingPoints() >= item.cost;
    }

    public boolean toggleItem(StarterItem item) {
        if (item == null) return false;

        if (selectedItems.remove(item)) {
            return true;
        }

        if (!canSelectItem(item)) return false;

        return selectedItems.add(item);
    }

    public int getPositiveTraitCount() {
        int count = 0;

        for (CharacterTrait trait : selectedTraits) {
            if (trait.isPositive()) count++;
        }

        return count;
    }

    public int getNegativeTraitCount() {
        int count = 0;

        for (CharacterTrait trait : selectedTraits) {
            if (trait.isNegative()) count++;
        }

        return count;
    }

    public boolean canSelectTrait(CharacterTrait trait) {

        if (trait == null || selectedTraits.contains(trait)) {
            return false;
        }

        for (CharacterTrait selected : selectedTraits) {
            if (trait.conflictsWith(selected)) {
                return false;
            }
        }

        if (trait.isPositive()) {
            return getPositiveTraitCount() < MAX_POSITIVE_TRAITS
                    && getRemainingPoints() >= trait.cost;
        }

        if (trait.isNegative()) {
            return getNegativeTraitCount() < MAX_NEGATIVE_TRAITS
                    && getNegativeTraitRefund() - trait.cost
                    <= MAX_TRAIT_REFUND;
        }

        return false;
    }

    public Set<CharacterTrait> getSelectedTraits() {
        return Set.copyOf(selectedTraits);
    }

    public boolean hasTrait(CharacterTrait trait) {
        return selectedTraits.contains(trait);
    }

    public boolean toggleTrait(CharacterTrait trait) {
        if (trait == null) return false;

        if (selectedTraits.remove(trait)) {
            return true;
        }

        if (!canSelectTrait(trait)) return false;

        return selectedTraits.add(trait);
    }

    public void reset() {
        selectedClass = CharacterClass.CLASSLESS;
        selectedItems.clear();
        selectedTraits.clear();
    }

    public void setSelectedClass(CharacterClass selectedClass) {
        this.selectedClass = Objects.requireNonNull(selectedClass);
    }
}