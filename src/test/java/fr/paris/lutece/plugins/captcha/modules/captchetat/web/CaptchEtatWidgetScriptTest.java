/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.captcha.modules.captchetat.web;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

/**
 * The CaptchEtat widget may be printed several times on one page (comment form above and below the comments, reply
 * forms). Its script must act on the widget of the clicked button and be bound once, not look elements up by id in the
 * whole document and bind every button of the page again for each copy.
 */
public class CaptchEtatWidgetScriptTest
{
    private static final Path TEMPLATE = Path.of( "webapp/WEB-INF/templates/skin/plugins/captcha/modules/captchetat/captchetat.html" );

    private static String source( ) throws IOException
    {
        return Files.readString( TEMPLATE, StandardCharsets.UTF_8 );
    }

    @Test
    public void testWidgetHasItsOwnContainer( ) throws IOException
    {
        String strSource = source( );
        int nContainer = strSource.indexOf( "data-captchetat-widget" );
        assertTrue( nContainer >= 0, "the widget must be wrapped in an element marked data-captchetat-widget" );
        assertTrue( nContainer < strSource.indexOf( "captchetat_uuid" ), "the uuid field must be inside the widget container" );
    }

    @Test
    public void testScriptWorksOnTheClickedWidget( ) throws IOException
    {
        String strScript = source( ).replaceFirst( "(?s).*<script>", "" );
        assertFalse( strScript.contains( "document.getElementById(" ), "the script must not look the widget elements up in the whole document" );
        assertFalse( strScript.contains( "document.querySelectorAll('[data-captchetat-action" ),
                "each copy of the widget must not bind every button of the page again" );
        assertTrue( strScript.contains( "closest('[data-captchetat-widget]')" ), "the script must find the widget of the clicked button" );
        assertTrue( strScript.contains( "window.captchetatWidgetBound" ), "the click listener must be bound once per page" );
    }
}
