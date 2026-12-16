import net.susu609.the8dungeon.datagen.*;
import net.susu609.the8dungeon.rune.*;

public class RuneRegistryVisualTest {

    public static void main(String[] args) {

        if (RuneRegistry.all().size() != 16) {
            throw new AssertionError(
                    "Expected 16 starter runes");
        }

        for (RuneDefinition d : RuneRegistry.all()) {

            RuneVisualSpec spec =
                    RuneSemanticAnalyzer.analyze(d);

            var first =
                    RuneTextureGenerator.generate(spec);

            var second =
                    RuneTextureGenerator.generate(spec);

            var layers =
                    RuneTextureGenerator.draw(first);

            if (!first.core().equals(second.core())
                    || !first.aura().equals(second.aura())) {

                throw new AssertionError(
                        d.id() + ": Non-deterministic output");
            }

            if (first.clipped() != 0) {
                throw new AssertionError(
                        d.id() + ": Clipped pixels");
            }

            if (layers.core().getWidth() != 64
                    || layers.core().getHeight() != 64) {

                throw new AssertionError(
                        d.id() + ": Invalid texture size");
            }

            if (!layers.core()
                    .getColorModel().hasAlpha()) {

                throw new AssertionError(
                        d.id() + ": Missing alpha channel");
            }

            System.out.println(
                    "PASS " + d.id()
                            + " | Score: "
                            + first.quality().score()
                            + " | Skipped marks: "
                            + first.skippedMarks());
        }

        System.out.println("All 16 runes passed.");
    }
}