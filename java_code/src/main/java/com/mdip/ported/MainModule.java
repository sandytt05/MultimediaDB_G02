package com.mdip.ported;

/** Python main.py: command-line operations represented by the existing Java entry point. */
public final class MainModule {
    private MainModule(){}
    public static void run_experiments(String[] args)throws Exception{com.mdip.Main.main(args);}
    public static void ingest_image(String[] args)throws Exception{com.mdip.Main.main(args);}
    public static void search_images(String[] args)throws Exception{com.mdip.Main.main(args);}
    public static void browse_database(String[] args)throws Exception{com.mdip.Main.main(args);}
    public static void show_menu(){System.out.println("detect, pgd-spsa, reference-attack, restore, filter, metrics, cbir, diagnose, ingest, list-db, gui");}
    public static String select_target_reference(String reference_path){return reference_path;}
    public static void diagnose_selected_image(String[] args)throws Exception{com.mdip.Main.main(args);}
    public static void main(String[] args)throws Exception{com.mdip.Main.main(args);}
}
