package com.adaptiverpg.combat;

import com.adaptiverpg.renderer.Element;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Tabel kelemahan/ketahanan elemen berbasis bioma serta pemetaan elemen ke efek status.
 *
 * Contoh utama:
 * - API sangat efektif (1.5x) terhadap musuh ES (Negeri Es) dan RACUN (Hutan Racun).
 * - ES sangat efektif (1.5x) terhadap musuh API (Gunung Api) dan PASIR (Gurun Pasir).
 * - Ketahanan elemen mengurangi kerusakan menjadi 0.7x.
 */
public final class ElementalAffinity {

    public static final double SUPER_EFFECTIVE_MULTIPLIER = 1.5;
    public static final double RESISTED_MULTIPLIER = 0.7;
    public static final double NEUTRAL_MULTIPLIER = 1.0;

    private static final Map<Element, Set<Element>> STRONG_AGAINST = new EnumMap<>(Element.class);
    private static final Map<Element, Set<Element>> WEAK_AGAINST = new EnumMap<>(Element.class);

    static {
        STRONG_AGAINST.put(Element.FIRE, EnumSet.of(Element.ICE, Element.POISON));
        WEAK_AGAINST.put(Element.FIRE, EnumSet.of(Element.FIRE, Element.SAND));

        STRONG_AGAINST.put(Element.ICE, EnumSet.of(Element.FIRE, Element.SAND));
        WEAK_AGAINST.put(Element.ICE, EnumSet.of(Element.ICE, Element.CRYSTAL));

        STRONG_AGAINST.put(Element.SAND, EnumSet.of(Element.THUNDER, Element.FIRE));
        WEAK_AGAINST.put(Element.SAND, EnumSet.of(Element.ICE, Element.POISON));

        STRONG_AGAINST.put(Element.POISON, EnumSet.of(Element.SAND, Element.CRYSTAL));
        WEAK_AGAINST.put(Element.POISON, EnumSet.of(Element.POISON, Element.VOID));

        STRONG_AGAINST.put(Element.DARK, EnumSet.of(Element.CRYSTAL, Element.VOID));
        WEAK_AGAINST.put(Element.DARK, EnumSet.of(Element.DARK, Element.THUNDER));

        STRONG_AGAINST.put(Element.CRYSTAL, EnumSet.of(Element.THUNDER, Element.ICE));
        WEAK_AGAINST.put(Element.CRYSTAL, EnumSet.of(Element.DARK, Element.POISON));

        STRONG_AGAINST.put(Element.THUNDER, EnumSet.of(Element.DARK, Element.ICE));
        WEAK_AGAINST.put(Element.THUNDER, EnumSet.of(Element.SAND, Element.CRYSTAL));

        STRONG_AGAINST.put(Element.VOID, EnumSet.of(Element.DARK, Element.POISON));
        WEAK_AGAINST.put(Element.VOID, EnumSet.of(Element.VOID, Element.CRYSTAL));
    }

    private ElementalAffinity() {}

    /**
     * Menghitung pengali kerusakan antara elemen penyerang dan elemen bertahan.
     */
    public static double multiplier(Element attackElement, Element defenderElement) {
        if (attackElement == null || defenderElement == null
            || attackElement == Element.NEUTRAL || defenderElement == Element.NEUTRAL) {
            return NEUTRAL_MULTIPLIER;
        }
        Set<Element> strong = STRONG_AGAINST.get(attackElement);
        if (strong != null && strong.contains(defenderElement)) {
            return SUPER_EFFECTIVE_MULTIPLIER;
        }
        Set<Element> weak = WEAK_AGAINST.get(attackElement);
        if (weak != null && weak.contains(defenderElement)) {
            return RESISTED_MULTIPLIER;
        }
        return NEUTRAL_MULTIPLIER;
    }

    public static boolean isSuperEffective(Element attackElement, Element defenderElement) {
        return multiplier(attackElement, defenderElement) > 1.01;
    }

    public static boolean isResisted(Element attackElement, Element defenderElement) {
        return multiplier(attackElement, defenderElement) < 0.99;
    }

    /**
     * Mengembalikan efek status yang berasosiasi dengan elemen serangan.
     */
    public static Optional<StatusEffect> statusFor(Element element) {
        if (element == null) {
            return Optional.empty();
        }
        return switch (element) {
            case FIRE -> Optional.of(StatusEffect.BURN);
            case ICE -> Optional.of(StatusEffect.FREEZE);
            case POISON, DARK -> Optional.of(StatusEffect.POISON);
            case THUNDER, CRYSTAL -> Optional.of(StatusEffect.SHOCK);
            case VOID, SAND -> Optional.of(StatusEffect.VOID);
            case NEUTRAL -> Optional.empty();
        };
    }

    /**
     * Mengembalikan daftar elemen yang efektif melawan elemen target (untuk petunjuk HUD).
     */
    public static String weaknessHint(Element defenderElement) {
        if (defenderElement == null || defenderElement == Element.NEUTRAL) {
            return "-";
        }
        StringBuilder sb = new StringBuilder();
        for (Element atk : Element.values()) {
            if (isSuperEffective(atk, defenderElement)) {
                if (sb.length() > 0) {
                    sb.append("/");
                }
                sb.append(atk.label);
            }
        }
        return sb.length() == 0 ? "-" : sb.toString();
    }

    /**
     * Elemen alternatif untuk transisi bos Fase 2 agar mengubah dinamika kelemahan.
     */
    public static Element shiftElement(Element current) {
        if (current == null || current == Element.NEUTRAL) {
            return Element.FIRE;
        }
        return switch (current) {
            case SAND -> Element.THUNDER;
            case ICE -> Element.CRYSTAL;
            case FIRE -> Element.VOID;
            case POISON -> Element.DARK;
            case DARK -> Element.FIRE;
            case CRYSTAL -> Element.ICE;
            case THUNDER -> Element.VOID;
            case VOID -> Element.DARK;
            default -> Element.FIRE;
        };
    }
}
