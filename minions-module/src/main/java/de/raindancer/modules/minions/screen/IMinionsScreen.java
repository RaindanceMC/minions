package de.raindancer.modules.minions.screen;

/** The menu grammar: greyed rather than hidden, every price said on its button, nothing paid for unasked. */
public interface IMinionsScreen {

    void open();

    default String describe() {
        String name = getClass().getSimpleName();
        return name.isEmpty() ? getClass().getName() : name;
    }
}
