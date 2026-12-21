package net.susu609.the8dungeon.character;

import org.jetbrains.annotations.Nullable;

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
    private final Set<StarterItem> selectedItems = EnumSet.noneOf(StarterItem.class);
    private final Set<CharacterTrait> selectedTraits = EnumSet.noneOf(CharacterTrait.class);
    private CharacterClass selectedClass = CharacterClass.CLASSLESS;

    public CharacterClass getSelectedClass() {
        return selectedClass;
    }

    public SelectionBlock getItemSelectionBlock(StarterItem item) {
        if (item == null) return SelectionBlock.INVALID;
        if (hasItem(item)) return SelectionBlock.ALREADY_SELECTED;
        if (getRemainingPoints() < item.cost) return SelectionBlock.NOT_ENOUGH_POINTS;
        return SelectionBlock.NONE;
    }

    public boolean isValid() {
        if (getRemainingPoints() < 0) return false;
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

    public int getRemainingPoints() {
        return getTotalPoints() - getSpentPoints();
    }

    public Set<StarterItem> getSelectedItems() {
        return Set.copyOf(selectedItems);
    }

    public boolean hasItem(StarterItem item) {
        return selectedItems.contains(item);
    }

    public boolean toggleTrait(CharacterTrait trait) {
        if (trait == null) return false;
        if (selectedTraits.remove(trait)) return true;
        return canSelectTrait(trait) && selectedTraits.add(trait);
    }

    public boolean canSelectItem(StarterItem item) {
        return getItemSelectionBlock(item) == SelectionBlock.NONE;
    }

    public void toggleItem(StarterItem item) {
        if (item == null) return;
        if (selectedItems.remove(item)) return;
        if (canSelectItem(item)) {
            selectedItems.add(item);
        }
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

    public @Nullable CharacterTrait findConflictingTrait(CharacterTrait trait) {
        if (trait == null) return null;
        for (CharacterTrait selected : selectedTraits) {
            if (trait.conflictsWith(selected)) return selected;
        }
        return null;
    }

    public SelectionBlock getTraitSelectionBlock(CharacterTrait trait) {
        if (trait == null)
            return SelectionBlock.INVALID;

        if (hasTrait(trait))
            return SelectionBlock.ALREADY_SELECTED;

        if (findConflictingTrait(trait) != null)
            return SelectionBlock.CONFLICT;

        if (trait.isPositive() && getRemainingPoints() < trait.cost)
            return SelectionBlock.NOT_ENOUGH_POINTS;

        if (!trait.isPositive() && !trait.isNegative())
            return SelectionBlock.INVALID;

        return SelectionBlock.NONE;
    }

    public boolean canSelectTrait(CharacterTrait trait) {
        return getTraitSelectionBlock(trait) == SelectionBlock.NONE;
    }

    public Set<CharacterTrait> getSelectedTraits() {
        return Set.copyOf(selectedTraits);
    }

    public boolean hasTrait(CharacterTrait trait) {
        return selectedTraits.contains(trait);
    }

    public enum SelectionBlock {
        NONE,
        INVALID,
        ALREADY_SELECTED,
        NOT_ENOUGH_POINTS,
        CONFLICT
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
