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
 * The captcha stays active while its engine exists, even when the plugin captchetat is disabled (decision 25/11): its
 * refresh must not go through the XPage of the plugin, which the portal refuses when the plugin is disabled.
 */
public class CaptchEtatRefreshUrlTest
{
    private static final Path TEMPLATE = Path.of( "webapp/WEB-INF/templates/skin/plugins/captcha/modules/captchetat/captchetat.html" );
    private static final String JSP = "jsp/site/plugins/captcha/modules/captchetat/RefreshCaptcha.jsp";

    @Test
    public void testRefreshDoesNotUseTheXPage( ) throws IOException
    {
        String strTemplate = Files.readString( TEMPLATE, StandardCharsets.UTF_8 );
        assertFalse( strTemplate.contains( "page=captchetat&view=refreshCaptcha" ), "the refresh must not depend on the XPage of the plugin" );
        assertTrue( strTemplate.contains( "fetch('" + JSP + "'" ), "the refresh must call " + JSP );
        String strJsp = Files.readString( Path.of( "webapp", JSP ), StandardCharsets.UTF_8 );
        assertTrue( strJsp.contains( "CaptchEtatRefresh.writeRefresh" ), strJsp );
    }
}
