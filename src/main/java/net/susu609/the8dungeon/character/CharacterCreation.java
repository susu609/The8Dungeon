package net.susu609.the8dungeon.character;

public class CharacterCreation {

    public static final int BASE_POINTS = 10;

    private CharacterClass selectedClass =
            CharacterClass.CLASSLESS;

    public CharacterClass getSelectedClass() {
        return selectedClass;
    }

    public void setSelectedClass(CharacterClass selectedClass) {
        this.selectedClass = selectedClass;
    }

    public int getRemainingPoints() {
        return BASE_POINTS + selectedClass.creationBonus;
    }

    public boolean isValid() {
        return getRemainingPoints() >= 0;
    }
}