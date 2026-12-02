package ru.evgeniy.multiki;

import android.content.Context;

import java.util.Random;

/** Задание «сделай сам» по теме сериала — руками, без экрана. */
public class Crafts {
    public static String task(Context c, String showId) {
        ShowItem s = (showId == null) ? null : Catalog.load(c).byId(showId);
        if (s != null && s.hasTopic("colors")) {
            return pick(
                    "Нарисуй героя тем цветом, который запомнил.",
                    "Найди в комнате две вещи такого же цвета и положи их рядом. Потом можно сфотографировать."
            );
        }
        if (s != null && s.hasTopic("count")) {
            return pick(
                    "Выложи на стол столько кубиков или ложек, сколько запомнил из серии. Посчитай вслух.",
                    "Нарисуй столько кружочков, сколько сможешь вспомнить персонажей."
            );
        }
        if (s != null && s.hasTopic("letters")) {
            return pick(
                    "Нарисуй большую букву, которую слышал, или сложи её из палочек и пластилина.",
                    "Пальцем на подносе с крупой или мукой напиши букву из песенки."
            );
        }
        if (s != null && s.hasTopic("songs")) {
            return "Спой кусочек песенки и хлопни в ладоши, потом нарисуй, кто пел.";
        }
        if (s != null && s.hasTopic("learn")) {
            return "Нарисуй, чему герой научился, или покажи это движение руками.";
        }
        if (s != null && s.calm) {
            return "Нарисуй спокойную картинку из серии или слепи героя из пластилина.";
        }
        return pick(
                "Нарисуй любимый кадр из серии.",
                "Построй из подушек или кубиков домик героя.",
                "Слепи героя из пластилина или теста."
        );
    }

    public static String morningChoice() {
        return "Что сегодня создадим? Можно сначала потанцевать или сначала сделать рисунок.";
    }

    private static String pick(String... a) {
        return a[new Random().nextInt(a.length)];
    }
}
