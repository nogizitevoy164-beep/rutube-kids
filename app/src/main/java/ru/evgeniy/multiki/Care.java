package ru.evgeniy.multiki;

import android.content.Context;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Пауза после 1–2 серий, вопросы без оценки, подсказка родителю
 * и предложение офлайн-игры. Не поощряет «ещё чуть-чуть посидеть в экране».
 */
public class Care {
    public static final int RESULT_ANOTHER = 1;
    public static final int RESULT_PLAY = 2;

    private static final String[] Q_GENERIC = {
            "Что делал герой?",
            "Кого вы увидели?",
            "Что было смешного или доброго?"
    };
    private static final String[] Q_COLORS = {
            "Какого цвета был предмет?",
            "Какой цвет вы заметили?"
    };
    private static final String[] Q_COUNT = {
            "Сколько их было? Можно посчитать на пальчиках.",
            "Было один или много?"
    };
    private static final String[] Q_LETTERS = {
            "Какую букву или песенку вы слышали?",
            "Какое слово запомнилось?"
    };
    private static final String[] Q_LEARN = {
            "Что нового узнал герой?",
            "Чему можно научиться из этой серии?"
    };
    private static final String[] PARENT = {
            "Спросите ребёнка, что он запомнил, и выслушайте любой ответ — без проверки «правильно ли».",
            "Покажите пальцем на экране (если ещё виден кадр) или вспомните вместе: «А что было дальше?»",
            "Свяжите серию с жизнью: «А у нас дома такого цвета есть чашка?»",
            "Если смотрите вместе, назовите вслух, что происходит — так ребёнку легче понять сюжет."
    };
    private static final String[] PLAY = {
            "Порисуй то, что только что видел.",
            "Повтори движение из мультика: шаг, прыжок или поворот.",
            "Построй башенку из кубиков или подушек.",
            "Обними взрослого и расскажи, что было в серии.",
            "Пойди к окну и найди что-нибудь того же цвета.",
            "Посчитай пальчики или игрушки рядом."
    };

    public static int autoplayMax(Context c) {
        int n = Prefs.autoplayMax(c);
        if (n < 1) n = 1;
        if (n > 2) n = 2;
        return n;
    }

    public static String question(Context c, String showId) {
        List<String> bag = new ArrayList<>();
        for (String s : Q_GENERIC) bag.add(s);
        ShowItem show = showOf(c, showId);
        if (show != null) {
            if (show.hasTopic("colors")) for (String s : Q_COLORS) bag.add(s);
            if (show.hasTopic("count")) for (String s : Q_COUNT) bag.add(s);
            if (show.hasTopic("letters")) for (String s : Q_LETTERS) bag.add(s);
            if (show.hasTopic("learn")) for (String s : Q_LEARN) bag.add(s);
            // Для спокойных сериалов вопрос тоже спокойный, без «угадай быстрее».
            if (show.calm) bag.add("Кто был добрый в этой серии?");
        }
        return bag.get(new Random().nextInt(bag.size()));
    }

    public static String parentHint(Context c, String showId) {
        return PARENT[new Random().nextInt(PARENT.length)];
    }

    public static String playIdea(Context c, String showId) {
        ShowItem show = showOf(c, showId);
        if (show != null && show.hasTopic("colors")) {
            return "Порисуй любимым цветом из мультика или найди такой цвет в комнате.";
        }
        if (show != null && show.hasTopic("count")) {
            return "Посчитай игрушки или шаги по комнате — без экрана.";
        }
        if (show != null && show.hasTopic("letters")) {
            return "Нарисуй букву или сложи её из палочек и кубиков.";
        }
        if (show != null && show.hasTopic("songs")) {
            return "Спой вместе кусочек песенки и похлопай в ладоши.";
        }
        return PLAY[new Random().nextInt(PLAY.length)];
    }

    public static String ritualLine() {
        return "Пора немного отдохнуть. Ты внимательно смотрел. Давай поиграем руками или просто посидим тихо.";
    }

    /** Дерево растёт от паузы и офлайн-игры, не от минут у экрана. */
    public static void rewardPause(Context c) {
        Favorites.recordCare(c);
    }

    private static ShowItem showOf(Context c, String showId) {
        if (showId == null || showId.isEmpty()) return null;
        return Catalog.load(c).byId(showId);
    }
}
