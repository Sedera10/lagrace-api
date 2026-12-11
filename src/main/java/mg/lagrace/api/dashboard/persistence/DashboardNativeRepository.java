package mg.lagrace.api.dashboard.persistence;

import mg.lagrace.api.booking.core.Booking;
import mg.lagrace.api.catalog.room.Room;
import mg.lagrace.api.customer.Customer;
import mg.lagrace.api.dashboard.dto.dashboard.DashboardDtos;
import mg.lagrace.api.payment.Payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import mg.lagrace.api.dashboard.dto.dashboard.DashboardDtos.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Native, read-only queries used only by the operations dashboard. */
@Repository
public class DashboardNativeRepository {
  private final JdbcTemplate jdbc;
  public DashboardNativeRepository(JdbcTemplate jdbc) { this.jdbc=jdbc; }
  public Progress arrivals(LocalDate d){return jdbc.queryForObject("select count(*),count(*) filter(where s.code in ('CHECK_IN','CHECK_OUT')) from booking_room r join booking_line_status s on s.id_booking_line_status=r.status_id where (r.is_active OR r.status_id=(SELECT id_booking_line_status FROM booking_line_status WHERE code='CHECK_OUT')) and r.check_in=?",(rs,n)->new Progress(rs.getLong(1),rs.getLong(2)),d);}
  public Progress departures(LocalDate d){return jdbc.queryForObject("select count(*),count(*) filter(where s.code='CHECK_OUT') from booking_room r join booking_line_status s on s.id_booking_line_status=r.status_id where (r.is_active OR r.status_id=(SELECT id_booking_line_status FROM booking_line_status WHERE code='CHECK_OUT')) and r.check_out=?",(rs,n)->new Progress(rs.getLong(1),rs.getLong(2)),d);}
  public Occupancy occupied(LocalDate d){return jdbc.queryForObject("select count(*) filter(where s.code='CHECK_IN'), (select count(*) from room where not is_deleted) from booking_room r join booking_line_status s on s.id_booking_line_status=r.status_id where r.is_active and r.check_in<=? and r.check_out>?",(rs,n)->{long o=rs.getLong(1),t=rs.getLong(2);return new Occupancy(o,t,t==0?BigDecimal.ZERO:BigDecimal.valueOf(o*100.0/t));},d,d);}
  public BigDecimal amountToCollect(){return jdbc.queryForObject("select coalesce(sum(greatest(balance,0)),0) from v_booking_balance x join booking b on b.id_booking=x.id_booking join booking_status s on s.id_booking_status=b.status_id where s.code in ('PENDING','CONFIRMED','IN_PROGRESS')",BigDecimal.class);}
  public BigDecimal collected(LocalDate d){return jdbc.queryForObject("select coalesce(sum(case when k.code in ('PAYMENT','ADVANCE') then p.amount when k.code='REFUND' then -p.amount else 0 end),0) from payment p join payment_kind k on k.id_kind=p.kind_id where (p.paid_at at time zone 'Indian/Antananarivo')::date=?",BigDecimal.class,d);}
  public long taskCount(LocalDate d){return jdbc.queryForObject("select (select count(*) from booking b join booking_status s on s.id_booking_status=b.status_id where s.code='PENDING')+(select count(*) from booking_room r join booking_line_status s on s.id_booking_line_status=r.status_id where r.is_active and s.code='CONFIRMED' and r.check_in<?)+(select count(*) from booking_room r join booking_line_status s on s.id_booking_line_status=r.status_id where r.is_active and s.code='CHECK_IN' and r.check_out<?)",Long.class,d,d);}
  public List<ArrivalDetail> arrivalsList(LocalDate d){return jdbc.query("select b.id_booking,concat_ws(' ',c.firstname,c.lastname),r.ref_room,rt.name,br.nights, exists(select 1 from payment p join payment_kind k on k.id_kind=p.kind_id where p.booking_id=b.id_booking and k.code='ADVANCE'),x.balance,s.name from booking_room br join booking b on b.id_booking=br.booking_id join customer c on c.id_customer=b.customer_id join room r on r.id_room=br.room_id join room_type rt on rt.id_type=r.type_id join booking_line_status s on s.id_booking_line_status=br.status_id join v_booking_balance x on x.id_booking=b.id_booking where (br.is_active OR br.status_id=(SELECT id_booking_line_status FROM booking_line_status WHERE code='CHECK_OUT')) and br.check_in=? order by r.ref_room limit 50",(rs,n)->new ArrivalDetail(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getString(4),rs.getInt(5),rs.getBoolean(6),rs.getBigDecimal(7),rs.getString(8)),d);}
  public List<DepartureDetail> departuresList(LocalDate d){return jdbc.query("select b.id_booking,concat_ws(' ',c.firstname,c.lastname),r.ref_room,x.balance, exists(select 1 from v_booking_line l where l.booking_id=b.id_booking and l.is_active),s.name from booking_room br join booking b on b.id_booking=br.booking_id join customer c on c.id_customer=b.customer_id join room r on r.id_room=br.room_id join booking_line_status s on s.id_booking_line_status=br.status_id join v_booking_balance x on x.id_booking=b.id_booking where (br.is_active OR br.status_id=(SELECT id_booking_line_status FROM booking_line_status WHERE code='CHECK_OUT')) and br.check_out=? order by r.ref_room limit 50",(rs,n)->new DepartureDetail(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getBigDecimal(4),rs.getBoolean(5),rs.getString(6)),d);}
  public List<RoomLive> roomsLive(LocalDate d){String sql="select x.id_booking,r.ref_room,rt.name,coalesce(x.state,'FREE'),x.client,x.check_in,x.check_out,x.balance from room r join room_type rt on rt.id_type=r.type_id left join lateral(select b.id_booking,concat_ws(' ',c.firstname,c.lastname) client,br.check_in,br.check_out,bal.balance,case when s.code='CHECK_IN' and br.check_out=? then 'LEAVING' when s.code='CHECK_IN' then 'OCCUPIED' when s.code='CONFIRMED' and br.check_in=? then 'ARRIVING' when s.code='CONFIRMED' then 'RESERVED' end state from booking_room br join booking b on b.id_booking=br.booking_id join customer c on c.id_customer=b.customer_id join booking_line_status s on s.id_booking_line_status=br.status_id join v_booking_balance bal on bal.id_booking=b.id_booking where br.room_id=r.id_room and br.is_active and ((s.code='CHECK_IN' and br.check_in<=? and br.check_out>?) or(s.code='CONFIRMED' and br.check_in>=?)) order by br.check_in limit 1)x on true where not r.is_deleted order by r.ref_room";return jdbc.query(sql,(rs,n)->new RoomLive(nullableLong(rs.getObject(1)),rs.getString(2),rs.getString(3),rs.getString(4),rs.getString(5),rs.getObject(6,LocalDate.class),rs.getObject(7,LocalDate.class),rs.getBigDecimal(8)),d,d,d,d,d);}
  private static Long nullableLong(Object value){return value==null?null:((Number)value).longValue();}
  public List<FreeRoom> freeRooms(LocalDate d){
    String sql="select r.id_room,r.ref_room,rt.name,rate.amount from room r join room_type rt on rt.id_type=r.type_id join room_status st on st.id_status=r.status_id "
      +"left join lateral(select rr.amount from room_rate rr join unit u on u.id_unit=rr.unit_id where rr.type_id=r.type_id and lower(u.service)='room' and lower(u.name)='nuit' and rr.valid_from<=? and (rr.valid_to is null or rr.valid_to>=?) order by (rr.valid_to is null),rr.valid_from desc,rr.id_rate desc limit 1) rate on true "
      +"where not r.is_deleted and lower(st.name)<>'hors service' "
      +"and not exists(select 1 from booking_room br join booking_line_status s on s.id_booking_line_status=br.status_id where br.room_id=r.id_room and br.is_active and s.code in ('CONFIRMED','CHECK_IN') and br.check_in<=? and br.check_out>?) "
      +"order by r.ref_room";
    return jdbc.query(sql,(rs,n)->new FreeRoom(rs.getLong(1),rs.getString(2),rs.getString(3),rs.getBigDecimal(4)),d,d,d,d);
  }
  public List<SpaceLive> spacesLive(LocalDate d){
    String sql="select name,state,next_dates from ("
      +"select s.name,"
      +"case when exists(select 1 from booking_space b join booking_line_status l on l.id_booking_line_status=b.status_id where b.space_id=s.id_space and b.is_active and b.event_date=? and l.code='CHECK_IN') then 'EVENT_IN_PROGRESS' "
      +"when exists(select 1 from booking_space b join booking_line_status l on l.id_booking_line_status=b.status_id where b.space_id=s.id_space and b.is_active and b.event_date=? and l.code='CONFIRMED') then 'EVENT_TODAY' else 'FREE' end state,"
      +"array(select b.event_date from booking_space b join booking_line_status l on l.id_booking_line_status=b.status_id where b.space_id=s.id_space and b.is_active and b.event_date>? and l.code='CONFIRMED' order by b.event_date limit 3) next_dates "
      +"from space s "
      +"union all "
      +"select m.name,"
      +"case when exists(select 1 from booking_meeting_room b join booking_line_status l on l.id_booking_line_status=b.status_id where b.meeting_room_id=m.id_meeting_room and b.is_active and b.service_date=? and l.code='CHECK_IN') then 'EVENT_IN_PROGRESS' "
      +"when exists(select 1 from booking_meeting_room b join booking_line_status l on l.id_booking_line_status=b.status_id where b.meeting_room_id=m.id_meeting_room and b.is_active and b.service_date=? and l.code='CONFIRMED') then 'EVENT_TODAY' else 'FREE' end,"
      +"array(select distinct b.service_date from booking_meeting_room b join booking_line_status l on l.id_booking_line_status=b.status_id where b.meeting_room_id=m.id_meeting_room and b.is_active and b.service_date>? and l.code='CONFIRMED' order by b.service_date limit 3) "
      +"from meeting_room m) x order by name";
    return jdbc.query(sql,(rs,n)->{
      java.sql.Array array=rs.getArray(3);
      List<LocalDate> dates=new java.util.ArrayList<>();
      if(array!=null) for(Object o:(Object[])array.getArray()) dates.add(((java.sql.Date)o).toLocalDate());
      return new SpaceLive(rs.getString(1),rs.getString(2),dates);
    },d,d,d,d,d,d);
  }
}
