package net.susu609.the8dungeon.character;

import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

public final class CharacterCreation {
    public static CharacterCreation fromSelections(CharacterClass characterClass,
                                                   Set<StarterItem> items,
                                                   Set<CharacterTrait> traits) {
        CharacterCreation creation = new CharacterCreation();
        creation.setSelectedClass(characterClass);
        creation.selectedItems.addAll(items);
        creation.selectedTraits.addAll(traits);
        return creation;
    }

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

    public boolean isValid() {
        if (getRemainingPoints() < 0 || getPositiveTraitCount() > MAX_POSITIVE_TRAITS
                || getNegativeTraitCount() > MAX_NEGATIVE_TRAITS
                || getNegativeTraitRefund() > MAX_TRAIT_REFUND) return false;
        for (CharacterTrait trait : selectedTraits) {
            if (findConflictingTrait(trait) != null) return false;
        }
        return true;
    }

    public int getEquipmentCost() {
        int total = 0;
        for (StarterItem item : selectedItems) total += item.cost;
        return total;
    }

    public int getPositiveTraitCost() {
        int total = 0;
        for (CharacterTrait trait : selectedTraits) if (trait.isPositive()) total += trait.cost;
        return total;
    }

    public int getNegativeTraitRefund() {
        int total = 0;
        for (CharacterTrait trait : selectedTraits) if (trait.isNegative()) total -= trait.cost;
        return total;
    }

    public int getTotalPoints() {
        return BASE_POINTS + selectedClass.creationBonus + getNegativeTraitRefund();
    }

    public int getSpentPoints() {
        return getEquipmentCost() + getPositiveTraitCost();
    }

    public SelectionBlock getItemSelectionBlock(StarterItem item) {
        if (item == null) return SelectionBlock.INVALID;
        if (hasItem(item)) return SelectionBlock.ALREADY_SELECTED;
        if (getRemainingPoints() < item.cost) return SelectionBlock.NOT_ENOUGH_POINTS;
        return SelectionBlock.NONE;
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
        return getItemSelectionBlock(item) == SelectionBlock.NONE;
    }

    public boolean toggleItem(StarterItem item) {
        if (item == null) return false;
        if (selectedItems.remove(item)) return true;
        return canSelectItem(item) && selectedItems.add(item);
    }

    public int getPositiveTraitCount() {
        int count = 0;
        for (CharacterTrait trait : selectedTraits) if (trait.isPositive()) count++;
        return count;
    }

    public int getNegativeTraitCount() {
        int count = 0;
        for (CharacterTrait trait : selectedTraits) if (trait.isNegative()) count++;
        return count;
    }

    public CharacterTrait findConflictingTrait(CharacterTrait trait) {
        if (trait == null) return null;
        for (CharacterTrait selected : selectedTraits) {
            if (trait.conflictsWith(selected)) return selected;
        }
        return null;
    }

    public SelectionBlock getTraitSelectionBlock(CharacterTrait trait) {
        if (trait == null) return SelectionBlock.INVALID;
        if (hasTrait(trait)) return SelectionBlock.ALREADY_SELECTED;
        if (findConflictingTrait(trait) != null) return SelectionBlock.CONFLICT;
        if (trait.isPositive()) {
            if (getPositiveTraitCount() >= MAX_POSITIVE_TRAITS)
                return SelectionBlock.POSITIVE_LIMIT;
            if (getRemainingPoints() < trait.cost) return SelectionBlock.NOT_ENOUGH_POINTS;
        } else if (trait.isNegative()) {
            if (getNegativeTraitCount() >= MAX_NEGATIVE_TRAITS)
                return SelectionBlock.NEGATIVE_LIMIT;
            if (getNegativeTraitRefund() - trait.cost > MAX_TRAIT_REFUND)
                return SelectionBlock.REFUND_LIMIT;
        } else {
            return SelectionBlock.INVALID;
        }
        return SelectionBlock.NONE;
    }

    public boolean canSelectTrait(CharacterTrait trait) {
        return getTraitSelectionBlock(trait) == SelectionBlock.NONE;
    }

    public boolean toggleTrait(CharacterTrait trait) {
        if (trait == null) return false;
        if (selectedTraits.remove(trait)) return true;
        return canSelectTrait(trait) && selectedTraits.add(trait);
    }

    public Set<CharacterTrait> getSelectedTraits() {
        return Set.copyOf(selectedTraits);
    }

    public boolean hasTrait(CharacterTrait trait) {
        return selectedTraits.contains(trait);
    }
    public enum SelectionBlock {
        NONE, INVALID, ALREADY_SELECTED, NOT_ENOUGH_POINTS,
        CONFLICT, POSITIVE_LIMIT, NEGATIVE_LIMIT, REFUND_LIMIT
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
