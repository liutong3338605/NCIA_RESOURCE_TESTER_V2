package com.raisecom.ncia.tester;

/**
 * CORBA manager names. The client logic is identical for nview and rcview;
 * these names are externalised so a site can adjust them without recompiling.
 */
public final class ManagerNames {

    private final Config cfg;

    public ManagerNames(Config cfg) {
        this.cfg = cfg;
    }

    public String managedElement() {
        return cfg.get("mgr.managedElement", "MSAP_ManagedElement");
    }

    public String equipment() {
        return cfg.get("mgr.equipment", "MSAP_EquipmentInventory");
    }

    public String ems() {
        return cfg.get("mgr.ems", "NCIA_EMS");
    }

    /** Manager used for EMS-wide alarm synchronisation. */
    public String emsAlarm() {
        return cfg.get("mgr.emsAlarm", "EMS");
    }

    public String subnetwork() {
        return cfg.get("mgr.subnetwork", "MultiLayerSubnetwork");
    }

    public String performance() {
        return cfg.get("mgr.performance", "RC_PerformanceManagement");
    }
}
