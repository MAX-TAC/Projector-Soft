"""Validate complete entry policy against the exact STOCK binary Manifest."""
import sys
import tempfile
import unittest
import zipfile
from pathlib import Path
from audit_8054_entrypoints import manifest, actions, REQUIRED
from collect_8054_module_classes import collect
from patch_8054_unified_manifest import patch_unified
from patch_8054_mainsettings import route_creation, provider_routes, common_cards, remote_keys
from standard_8054_routes import MAIN, PROJECTION, TARGETS, MOVE_ACTIONS, ADD_ACTIONS

STOCK=Path(sys.argv.pop(1)) if len(sys.argv)>1 and not sys.argv[1].startswith('-') else None


class StandardRoutesTest(unittest.TestCase):
    @unittest.skipIf(STOCK is None,'pass exact STOCK APK to verify the complete Manifest')
    def test_exact_manifest_has_all_required_routes_and_preserves_every_original_component_contract(self):
        before=manifest(STOCK)
        with zipfile.ZipFile(STOCK) as source, tempfile.TemporaryDirectory() as folder:
            path=Path(folder)/'manifest.apk'
            with zipfile.ZipFile(path,'w') as archive:
                archive.writestr('AndroidManifest.xml',patch_unified(source.read('AndroidManifest.xml'),250))
            after=manifest(path)
        self.assertEqual(before['application'],after['application'])
        self.assertEqual(before['permissions'],after['permissions'])
        self.assertEqual({**before['attrs'],'versionCode':250},after['attrs'])
        for name,node in before['components'].items():
            self.assertEqual(node['attrs'],after['components'][name]['attrs'],name)
        old,new=actions(before),actions(after)
        for a in REQUIRED:self.assertTrue(new.get('android.settings.'+a),a)
        for a,items in old.items():
            if a in MOVE_ACTIONS:
                self.assertEqual([MOVE_ACTIONS[a]],[i['component'] for i in new[a]])
            else:
                for item in items:self.assertIn(item,new[a],a)
                added=[i for i in new[a] if i not in items]
                self.assertEqual(1 if a=='android.intent.action.MAIN' else 0,len(added),a)
        for old_name,target in TARGETS.items():
            node=after['components']['dev.projectorsoft.tvsettings.'+old_name]
            self.assertEqual('activity-alias',node['tag']);self.assertEqual(target,node['attrs']['targetActivity'])
            self.assertFalse(node['children'])
        self.assertFalse(after['components']['com.android.tv.settings.mod.SettingsLauncher']['children'])
        self.assertFalse(after['components']['com.android.tv.settings.partnercustomizer.inputs.InputsActivity']['attrs']['exported'])
        self.assertEqual({'activity'}, {after['components'][PROJECTION]['tag']})
        # A third-party details request must retain its package URI contract.
        self.assertEqual(old['android.settings.APPLICATION_DETAILS_SETTINGS'],new['android.settings.APPLICATION_DETAILS_SETTINGS'])

    def test_production_collection_excludes_fixtures_even_if_they_share_our_package(self):
        with tempfile.TemporaryDirectory() as folder:
            root=Path(folder);source=root/'source';compiled=root/'classes';source.mkdir();compiled.mkdir()
            (source/'Real.java').write_text('package dev.projectorsoft.tvsettings; class Real {}')
            output=compiled/'dev/projectorsoft/tvsettings';output.mkdir(parents=True)
            for name in ('Real','Real$Inner','ModSettingsActivity','SoundSettingsActivity'):(output/(name+'.class')).touch()
            self.assertEqual(['Real$Inner.class','Real.class'],[p.name for p in collect(compiled,[source])])
            (output/'Real.class').unlink()
            with self.assertRaises(ValueError):collect(compiled,[source])

    def test_route_prefix_preserves_original_method_and_registers(self):
        code='.method protected createSettingsFragment()Landroidx/fragment/app/Fragment;\n    .locals 2\n    const-string v0, "sound_style"\n    return-object p0\n.end method'
        changed=route_creation(code)
        self.assertRegex(changed,r':projectorsoft_original_route\s+const-string v0, "sound_style"')
        self.assertEqual(1,changed.count('.locals 2'))
        for bad in (changed,code.replace('.locals 2','.locals 0')):
            with self.assertRaises(ValueError):route_creation(bad)
        with self.assertRaises(ValueError):remote_keys('.method public onKeyUp(ILandroid/view/KeyEvent;)Z')

    def test_oem_debug_line_stays_at_the_original_instruction_address_before_its_label(self):
        code='.method protected createSettingsFragment()Landroidx/fragment/app/Fragment;\n    .locals 2\n\n    .line 28\n    const-string v0, "stock"\n    return-object p0\n.end method'
        changed=route_creation(code)
        self.assertIn('.line 28\n\n    :projectorsoft_original_route\n    const-string v0, "stock"',changed)
        self.assertEqual(1,changed.count('.line 28'))


if __name__=='__main__':unittest.main()
