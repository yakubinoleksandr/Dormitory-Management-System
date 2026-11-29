package ua.kpi.dormitory.inventory;

/** Вільне ліжко-місце для переселення: bedId використовує клієнт, людині показується кімната й номер місця. */
public record FreeBedRow(Long bedId, Long roomId, int floor, String roomNumber, int bedNumber) { }
