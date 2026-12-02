package ru.evgeniy.multiki;

import android.content.Context;

/**
 * Небольшая сюжетная рамка детского режима.
 * Прогресс строится на заботе, творчестве и движении, а не на времени у экрана.
 * Нет штрафов за пропуск дня и нет случайных платных наград.
 */
public final class StoryProgress {
    private StoryProgress() {}

    public static final class State {
        public final int chapter;
        public final String title;
        public final String text;
        public final String next;

        State(int chapter, String title, String text, String next) {
            this.chapter = chapter;
            this.title = title;
            this.text = text;
            this.next = next;
        }
    }

    public static State current(Context c) {
        int care = Math.max(0, Favorites.careCount(c));
        if (care < 1) {
            return new State(1, "Глава 1 · Первое семечко",
                    "Выбери историю — и посади её в сад.",
                    "Выбрать первую историю");
        }
        if (care < 3) {
            return new State(2, "Глава 2 · Тёплый листик",
                    "Можно смотреть, творить или сделать спокойную паузу.",
                    "Продолжить заботиться о саде");
        }
        if (care < 6) {
            return new State(3, "Глава 3 · Тропинка дружбы",
                    "Твоя тропинка растёт. Выбери следующее занятие.",
                    "Выбрать спокойное занятие");
        }
        if (care < 10) {
            return new State(4, "Глава 4 · Голос героя",
                    "Выбери: смотреть, двигаться, творить или отдохнуть.",
                    "Сделать свой выбор");
        }
        return new State(5, "Глава 5 · Сад, который растёт",
                "Сад вырос. Можно продолжить историю или начать новую.",
                "Открыть любимую историю");
    }
}
