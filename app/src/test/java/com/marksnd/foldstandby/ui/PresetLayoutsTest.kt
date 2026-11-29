package com.marksnd.foldstandby.ui

import org.junit.Assert.*
import org.junit.Test

class PresetLayoutsTest {
    @Test fun allLayoutsKeepMusicPanelAndControlsOnScreen(){
        for(view in PresetViewport.entries){
            val b=presetLayout(view).music
            assertTrue(b.x>=0 && b.y>=0 && b.width>0 && b.height>0)
            assertTrue(b.x+b.width<=view.width && b.y+b.height<=view.height)
            val centers=musicControlCenters(b)
            centers.forEach{(x,y)->assertTrue(x in b.x..b.x+b.width && y in b.y..b.y+b.height)}
            assertEquals(3,centers.size)
            assertEquals(view,PresetViewport.forScreen(view.display,view.width>=view.height))
        }
    }
}
