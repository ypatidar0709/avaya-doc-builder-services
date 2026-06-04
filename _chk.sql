connect -name sautst
set pagesize 100
set linesize 180
set long 60
col accessor format a32
col comparator format a8
col value_to_compare format a18
col cname format a26
prompt === content sets for Avaya Infinity (with criteria) ===
select cc.content_set_id, oam.accessor, cc.comparator, cc.value_to_compare from content_criteria cc, offer_accessor_mapping oam, offer_definition od where cc.accessor_mapping_id=oam.objectid and oam.offer_id=od.objectid(+) and cc.deleted!='y' and od.name='Avaya Infinity' order by cc.content_set_id;
exit
