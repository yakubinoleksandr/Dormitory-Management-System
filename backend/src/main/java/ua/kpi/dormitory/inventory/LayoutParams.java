package ua.kpi.dormitory.inventory;

/**
 * Параметри генерації номерного фонду.
 * @param floors          кількість поверхів (N)
 * @param blocksPerFloor  кількість блоків на поверсі (K); ігнорується для CORRIDOR
 * @param roomsPerUnit    кімнат на поверсі (CORRIDOR) або на блок (BLOCK) (M)
 * @param capacity        ліжко-місць у кімнаті, 1..4
 */
public record LayoutParams(int floors, int blocksPerFloor, int roomsPerUnit, int capacity) {
    public LayoutParams {
        if (floors < 1) {
            throw new IllegalArgumentException("Кількість поверхів має бути не менше 1");
        }
        if (roomsPerUnit < 1 || roomsPerUnit > 99) {
            throw new IllegalArgumentException("Кількість кімнат на поверсі або в блоці — від 1 до 99");
        }
        if (capacity < 1 || capacity > 4) {
            throw new IllegalArgumentException("Кількість ліжок у кімнаті — від 1 до 4");
        }
    }
}
