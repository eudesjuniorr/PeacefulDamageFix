package peaceful;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * Runtime helper for PeacefulDamageFix.
 * Uses reflection to bypass difficulty scaling on damage sources
 * (steam, frost) when playing in Peaceful mode.
 */
public class PeacefulDamageHelper {

    private static boolean initialized = false;
    private static boolean available = false;

    private static Field difficultyScaledField;
    private static Field worldField;

    /**
     * Called at the start of EntityPlayer.attackEntityFrom(DamageSource, float).
     */
    public static void fixSource(Object source, Object player) {
        if (!initialized) {
            initialized = true;
            try {
                init(source, player);
            } catch (Exception e) {
                System.err.println("[PeacefulDamageFix] Init failed: " + e.getMessage());
            }
        }
        if (!available)
            return;

        try {
            if (!difficultyScaledField.getBoolean(source))
                return;

            Object world = worldField.get(player);
            if (world == null)
                return;

            Object difficulty = findDifficulty(world);
            if (difficulty instanceof Enum && ((Enum<?>) difficulty).ordinal() == 0) {
                difficultyScaledField.setBoolean(source, false);
            }
        } catch (Exception e) {
            // Silently fail — don't spam logs every tick
        }
    }

    private static void init(Object source, Object player) throws Exception {
        difficultyScaledField = findDifficultyScaledField(source);
        if (difficultyScaledField == null) {
            System.err.println("[PeacefulDamageFix] Could not find difficultyScaled field");
            return;
        }

        worldField = findFieldByNames(player.getClass(), "worldObj", "field_70170_p");
        if (worldField == null) {
            System.err.println("[PeacefulDamageFix] Could not find worldObj field");
            return;
        }

        available = true;
        System.out.println("[PeacefulDamageFix] Initialized — field: " + difficultyScaledField.getName());
    }

    /**
     * Find the difficultyScaled boolean field in DamageSource via behavioral
     * detection.
     */
    private static Field findDifficultyScaledField(Object source) {
        Class<?> cls = getDamageSourceClass(source);

        // Try known names first (must be boolean)
        Field f = findBooleanFieldByNames(cls,
                "difficultyScaled", "isDifficultyScaled", "field_76370_b");
        if (f != null)
            return f;

        // Behavioral detection: create test DamageSource, call setDifficultyScaled,
        // see which boolean field flips from false to true
        try {
            Method setter = findMethod(cls, "func_76351_m", "setDifficultyScaled");
            if (setter == null)
                return null;

            for (Field candidate : cls.getDeclaredFields()) {
                if (candidate.getType() != boolean.class)
                    continue;
                candidate.setAccessible(true);
                try {
                    Object freshTest = cls.getConstructor(String.class).newInstance("_pdfix_test");
                    boolean before = candidate.getBoolean(freshTest);
                    if (before)
                        continue;
                    setter.invoke(freshTest);
                    if (candidate.getBoolean(freshTest))
                        return candidate;
                } catch (Exception e) {
                    /* skip */ }
            }
        } catch (Exception e) {
            /* fall through */ }
        return null;
    }

    private static Class<?> getDamageSourceClass(Object source) {
        Class<?> cls = source.getClass();
        while (cls != null && !cls.getSimpleName().equals("DamageSource")) {
            cls = cls.getSuperclass();
        }
        return cls != null ? cls : source.getClass();
    }

    // ================================================================
    // Difficulty detection
    // ================================================================

    private static Field cachedDifficultyField;
    private static boolean difficultyFieldSearched = false;

    private static Object findDifficulty(Object world) {
        if (!difficultyFieldSearched) {
            difficultyFieldSearched = true;
            cachedDifficultyField = findFieldByNames(world.getClass(),
                    "difficultySetting", "field_73013_u");
            if (cachedDifficultyField == null) {
                for (Field ff : world.getClass().getFields()) {
                    if (ff.getType().isEnum() && ff.getType().getSimpleName().contains("Difficulty")) {
                        try {
                            ff.setAccessible(true);
                            cachedDifficultyField = ff;
                            break;
                        } catch (Exception e) {
                            /* skip */ }
                    }
                }
            }
        }
        if (cachedDifficultyField != null) {
            try {
                return cachedDifficultyField.get(world);
            } catch (Exception e) {
                /* fall through */ }
        }
        return null;
    }

    // ================================================================
    // Reflection utilities
    // ================================================================

    private static Field findFieldByNames(Class<?> cls, String... names) {
        for (String name : names) {
            Class<?> c = cls;
            while (c != null) {
                try {
                    Field f = c.getDeclaredField(name);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException e) {
                    c = c.getSuperclass();
                }
            }
        }
        return null;
    }

    private static Field findBooleanFieldByNames(Class<?> cls, String... names) {
        for (String name : names) {
            Class<?> c = cls;
            while (c != null) {
                try {
                    Field f = c.getDeclaredField(name);
                    if (f.getType() == boolean.class) {
                        f.setAccessible(true);
                        return f;
                    }
                } catch (NoSuchFieldException e) {
                    /* continue */ }
                c = c.getSuperclass();
            }
        }
        return null;
    }

    private static Method findMethod(Class<?> cls, String... names) {
        for (String name : names) {
            try {
                Method m = cls.getMethod(name);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException e) {
                /* try next */ }
        }
        return null;
    }
}
