package ua.kpi.dormitory.search;

import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;

/** Лише читання. Пошук обмежено переданим набором дозволених гуртожитків. */
@Repository
public class SearchRepository {
    private static final int LIMIT = 50;
    private final EntityManager em;

    public SearchRepository(EntityManager em) { this.em = em; }

    public List<ResidentHit> residents(String like, Collection<Long> dormitoryIds) {
        return em.createQuery("""
                select new ua.kpi.dormitory.search.ResidentHit(p.account.id, p.fullName, s.contractNumber,
                       r.roomNumber, d.nameOrNumber, s.status, s.id, s.startDate, s.endDate)
                from Settlement s
                  join s.bed b join b.room r join r.dormitory d
                  join ua.kpi.dormitory.profile.ResidentProfile p on p.account = s.residentAccount
                where d.id in :ids
                  and (lower(p.fullName) like :q or lower(s.contractNumber) like :q)
                order by p.fullName""", ResidentHit.class)
                .setParameter("ids", dormitoryIds).setParameter("q", like).setMaxResults(LIMIT).getResultList();
    }

    /**
     * Студенти без договору, які подали заяву (PENDING) до одного з дозволених гуртожитків (D-10).
     * Рядок: accountId, fullName, назва гуртожитку заяви.
     */
    public List<Object[]> applicants(String like, Collection<Long> dormitoryIds) {
        return em.createQuery("""
                select p.account.id, p.fullName, d.nameOrNumber
                from ua.kpi.dormitory.settlement.SettlementApplication a
                  join a.dormitory d
                  join ua.kpi.dormitory.profile.ResidentProfile p on p.account = a.residentAccount
                where d.id in :ids
                  and a.status = ua.kpi.dormitory.settlement.ApplicationStatus.PENDING
                  and lower(p.fullName) like :q
                order by p.fullName""", Object[].class)
                .setParameter("ids", dormitoryIds).setParameter("q", like).setMaxResults(LIMIT).getResultList();
    }

    /** Для адміністратора: будь-який мешканець за ПІБ, навіть без заяви й договору. Рядок: accountId, fullName. */
    public List<Object[]> anyResidents(String like) {
        return em.createQuery("""
                select p.account.id, p.fullName
                from ua.kpi.dormitory.profile.ResidentProfile p
                where lower(p.fullName) like :q
                order by p.fullName""", Object[].class)
                .setParameter("q", like).setMaxResults(LIMIT).getResultList();
    }

    public List<RoomHit> rooms(String like, Collection<Long> dormitoryIds) {
        return em.createQuery("""
                select new ua.kpi.dormitory.search.RoomHit(r.id, r.roomNumber, d.id, d.nameOrNumber)
                from Room r join r.dormitory d
                where d.id in :ids and lower(r.roomNumber) like :q
                order by d.nameOrNumber, r.floor, r.roomNumber""", RoomHit.class)
                .setParameter("ids", dormitoryIds).setParameter("q", like).setMaxResults(LIMIT).getResultList();
    }

    public List<DormitoryHit> dormitories(String like, Collection<Long> dormitoryIds) {
        return em.createQuery("""
                select new ua.kpi.dormitory.search.DormitoryHit(d.id, d.nameOrNumber, d.address)
                from Dormitory d
                where d.id in :ids and (lower(d.nameOrNumber) like :q or lower(d.address) like :q)
                order by d.nameOrNumber""", DormitoryHit.class)
                .setParameter("ids", dormitoryIds).setParameter("q", like).setMaxResults(LIMIT).getResultList();
    }
}
